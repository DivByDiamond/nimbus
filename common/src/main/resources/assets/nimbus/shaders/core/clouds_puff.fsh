#version 330 core
// Ray / box intersection for the blocky cloud boxes. The optical depth is the length of the ray inside the box, so a
// ray that only clips an edge or a corner is thin and translucent while the body is dense.
//   pass 0 (nearest): writes the G-buffer of the nearest box face and its depth (depth test on)
//   pass 1 (thickness): adds the optical depth of the box along the ray (additive, depth test off)

in vec3 v_rel;
flat in vec3 v_center;
flat in vec3 v_radius;
flat in vec2 v_yaw;
flat in vec4 v_heap;
flat in vec3 v_shade;

layout(location = 0) out vec4 out_surface;   // pass 1: the thickness target is bound to this location
layout(location = 1) out vec4 out_detail;

uniform sampler2D u_scene_depth;
uniform sampler2D u_dh_depth;     // Distant Horizons LOD terrain, which is not in the scene depth
uniform mat4 u_dh_inverse_proj;
uniform float u_dh_enabled;
uniform float u_dh_empty_depth;   // value of a pixel without LOD terrain
uniform float u_dh_zero_to_one;   // 1 when the stored depth is the NDC z itself
uniform mat4 u_view_proj;
uniform vec2 u_depth_range;   // near, far of the game's projection (scene depth)
uniform float u_cloud_far;    // far plane of u_view_proj, past the game's one next to far terrain
uniform vec3 u_cam_forward;
uniform vec4 u_fade;          // draw distance, fog fade start, fog fade end, fog hide-all
uniform float u_pass;
uniform float u_band;
uniform float u_weight;        // share of this window while two windows of the band cross-fade, else 1
uniform float u_res_scale;     // 1 at full resolution, 2 when the cloud targets are half size
uniform float u_reversed_depth; // 1 when near is depth 1 and far is depth 0 (26.3 renderpearl)

/** Distance along the ray to a stored scene depth; very far for the sky. */
float gameDistance(float depth, vec3 dir) {
    float near = u_depth_range.x;
    float far = u_depth_range.y;
    float eye;
    if (u_reversed_depth > 0.5) {
        if (depth <= 0.0) return 1.0e9;
        eye = near * far / (far * depth + near * (1.0 - depth));
    } else {
        if (depth >= 1.0) return 1.0e9;
        float z = depth * 2.0 - 1.0;
        eye = 2.0 * near * far / (far + near - z * (far - near));
    }
    return eye / max(dot(dir, u_cam_forward), 1.0e-3);
}

/** Distance to the Distant Horizons terrain at a scene pixel; very far where it drew nothing. */
float distantDistance(ivec2 pixel) {
    vec2 uv = (vec2(pixel) + 0.5) / vec2(textureSize(u_scene_depth, 0));
    ivec2 size = textureSize(u_dh_depth, 0);
    float depth = texelFetch(u_dh_depth, min(ivec2(uv * vec2(size)), size - 1), 0).r;
    if (depth == u_dh_empty_depth) return 1.0e9;
    float z = u_dh_zero_to_one > 0.5 ? depth : depth * 2.0 - 1.0;
    vec4 view = u_dh_inverse_proj * vec4(uv * 2.0 - 1.0, z, 1.0);
    return length(view.xyz / view.w);
}

float pixelDistance(ivec2 pixel, vec3 dir) {
    ivec2 p = min(pixel, textureSize(u_scene_depth, 0) - 1);
    float scene = gameDistance(texelFetch(u_scene_depth, p, 0).r, dir);
    return u_dh_enabled > 0.5 ? min(scene, distantDistance(p)) : scene;
}

/** Distance along the ray to the scene behind this cloud pixel. */
float sceneDistance(vec3 dir) {
    if (u_res_scale > 1.5) {
        // One cloud pixel covers 2 x 2 scene pixels: take the farthest, so no cloud is lost at a terrain edge (the
        // full resolution composite depth test still hides the cloud exactly behind the vanilla terrain).
        ivec2 base = ivec2(gl_FragCoord.xy) * 2;
        return max(max(pixelDistance(base, dir), pixelDistance(base + ivec2(1, 0), dir)),
            max(pixelDistance(base + ivec2(0, 1), dir), pixelDistance(base + ivec2(1, 1), dir)));
    }
    return pixelDistance(ivec2(gl_FragCoord.xy), dir);
}

/** Cube size on screen, in cloud pixels, below which the faces start to merge into the heap shape, and where fully. */
const float FAR_PIXELS_START = 5.0;
const float FAR_PIXELS_END = 2.0;
/** Blocks along the ray where the clouds turn from haze (drawn apart by the composite) into faces. */
const float HAZE_NEAR = 10.0;
const float HAZE_FAR = 40.0;

vec3 toLocal(vec3 v) {
    return vec3(v.x * v_yaw.x + v.z * v_yaw.y, v.y, -v.x * v_yaw.y + v.z * v_yaw.x);
}

vec3 toWorld(vec3 v) {
    return vec3(v.x * v_yaw.x - v.z * v_yaw.y, v.y, v.x * v_yaw.y + v.z * v_yaw.x);
}

void main() {
    vec3 dir = normalize(v_rel);
    // Angle one cloud pixel spans; taken before any discard, where the derivatives are defined.
    float pixelAngle = max(length(fwidth(dir)), 1.0e-5);
    vec3 o = toLocal(-v_center);
    vec3 d = toLocal(dir);
    vec3 inv = 1.0 / (abs(d) + 1.0e-6) * sign(d + 1.0e-9);
    vec3 t1 = (-v_radius - o) * inv;
    vec3 t2 = (v_radius - o) * inv;
    vec3 tNear = min(t1, t2);
    vec3 tFar = max(t1, t2);
    float enter = max(max(tNear.x, tNear.y), tNear.z);
    float leave = min(min(tFar.x, tFar.y), tFar.z);
    float t0 = max(enter, 0.0);
    float t1c = min(leave, sceneDistance(dir));
    if (t1c <= t0) discard;
    // Near the camera the ray goes through haze without faces: a box face right next to the camera is a hard wall,
    // not a cloud. Up to HAZE_NEAR it is all haze, past HAZE_FAR all faces, in between it turns gradually. The split
    // keeps the whole optical depth, so a box melts into haze as the camera flies in.
    float growth = v_shade.z * v_shade.z * u_weight;
    float midStart = max(t0, HAZE_NEAR);
    float midEnd = min(t1c, HAZE_FAR);
    float mid = max(midEnd - midStart, 0.0);
    float midFaces = smoothstep(HAZE_NEAR, HAZE_FAR, 0.5 * (midStart + midEnd));
    float haze = (max(min(t1c, HAZE_NEAR) - t0, 0.0) + mid * (1.0 - midFaces)) * growth;
    float optical = (max(t1c - max(t0, HAZE_FAR), 0.0) + mid * midFaces) * growth;

    if (u_pass > 0.5) {
        out_surface = vec4(optical, haze, 0.0, 0.0);
        return;
    }

    // A cube that is still fading in, or that is mostly haze, does not define the surface.
    // While two windows cross-fade, the one with the larger share gives the surface.
    if (v_shade.z < 0.45 || u_weight < 0.5 || optical < 0.35 * (optical + haze)) discard;
    float tEntry = max(t0, u_depth_range.x * 2.0);
    vec3 hit = dir * tEntry;
    // Normal of the entry face; from inside a box, the face looks at the camera.
    vec3 local;
    if (enter == tNear.x) local = vec3(-sign(d.x), 0.0, 0.0);
    else if (enter == tNear.y) local = vec3(0.0, -sign(d.y), 0.0);
    else local = vec3(0.0, 0.0, -sign(d.z));
    vec3 n = enter <= 0.0 ? -dir : toWorld(local);

    float height = clamp((hit.y - v_heap.y) / max(v_heap.w, 1.0), 0.0, 1.0);
    // Crevices: a face that looks into the heap is tucked between other boxes and gets less sky light.
    vec3 core = vec3(v_heap.x, v_heap.y + v_heap.w * 0.45, v_heap.z);
    float facing = dot(n, normalize(hit - core));
    float ao = v_shade.x * mix(0.78, 1.0, smoothstep(-0.6, 0.5, facing));

    // Far away a cube spans a few pixels and the faces of neighbouring cubes would alternate pixel by pixel, a
    // striped noise. There the face normal and the occlusion give way to the smooth shape of the whole heap, so a
    // distant cloud reads as one shaded mass; near cubes keep their faces.
    float cubePixels = 2.0 * (v_radius.x + v_radius.y + v_radius.z) / 3.0 / (tEntry * pixelAngle);
    float blend = 1.0 - smoothstep(FAR_PIXELS_END, FAR_PIXELS_START, cubePixels);
    if (blend > 0.0 && enter > 0.0) {
        vec3 rel = hit - core;
        vec3 heapN = normalize(vec3(rel.x, rel.y * 2.5 + v_heap.w * 0.2, rel.z));
        n = normalize(mix(n, heapN, blend));
        ao = mix(ao, 0.92 * mix(0.82, 1.0, height), blend);
    }

    float horizontal = length(hit.xz);
    // Next to far terrain (the cloud far plane is pushed out) the clouds keep going almost to the end of the range,
    // so the sky stays filled down to the distant land; otherwise they melt away over the outer third.
    float fadeStart = u_cloud_far > u_depth_range.y * 1.01 ? 0.84 : 0.68;
    float far = smoothstep(u_fade.x * fadeStart, u_fade.x * 0.98, horizontal);
    vec4 clip = u_view_proj * vec4(hit, 1.0);
    float plane = smoothstep(u_cloud_far * 0.78, u_cloud_far * 0.97, clip.w);
    float fog = max(u_fade.w, smoothstep(u_fade.y, u_fade.z, length(hit)));
    float fade = max(max(far, plane), fog);

    float ndcDepth = clip.z / clip.w;
    gl_FragDepth = clamp(u_reversed_depth > 0.5 ? ndcDepth : ndcDepth * 0.5 + 0.5, 0.0, 1.0);
    out_surface = vec4(n * 0.5 + 0.5, height);
    out_detail = vec4(ao, fade, v_shade.y, u_band / 3.0);
}
