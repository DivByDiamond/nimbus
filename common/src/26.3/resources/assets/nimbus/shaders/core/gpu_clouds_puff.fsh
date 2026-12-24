#version 330
#extension GL_ARB_separate_shader_objects : require
layout(location = 0) in vec3 v_rel;
layout(location = 1) flat in vec3 v_center;
layout(location = 2) flat in vec3 v_radius;
layout(location = 3) flat in vec2 v_yaw;
layout(location = 4) flat in vec4 v_heap;
layout(location = 5) flat in vec3 v_shade;

layout(std140) uniform CloudPuff {
    mat4 viewProj;
    vec4 fade;
    vec4 origin;
    vec4 depthRange;
    vec4 camForwardTime;
    vec4 misc;
};

uniform sampler2D u_scene_depth;

layout(location = 0) out vec4 out_main;
#ifndef THICKNESS
layout(location = 1) out vec4 out_detail;
#endif

float sceneDistance(vec3 dir) {
    float depth;
    if (depthRange.z > 1.5) {
        ivec2 size = textureSize(u_scene_depth, 0) - 1;
        ivec2 base = ivec2(gl_FragCoord.xy) * 2;
        float d00 = texelFetch(u_scene_depth, min(base, size), 0).r;
        float d10 = texelFetch(u_scene_depth, min(base + ivec2(1, 0), size), 0).r;
        float d01 = texelFetch(u_scene_depth, min(base + ivec2(0, 1), size), 0).r;
        float d11 = texelFetch(u_scene_depth, min(base + ivec2(1, 1), size), 0).r;
        depth = depthRange.w > 0.5 ? min(min(d00, d10), min(d01, d11)) : max(max(d00, d10), max(d01, d11));
    } else {
        ivec2 size = textureSize(u_scene_depth, 0) - 1;
        depth = texelFetch(u_scene_depth, min(ivec2(gl_FragCoord.xy), size), 0).r;
    }
    float near = depthRange.x;
    float far = depthRange.y;
    if (depthRange.w > 0.5) {
        if (depth <= 0.0) return 1.0e9;
        float eye = near * far / (far * depth + near * (1.0 - depth));
        return eye / max(dot(dir, camForwardTime.xyz), 1.0e-3);
    }
    if (depth >= 1.0) return 1.0e9;
    float z = depth * 2.0 - 1.0;
    float eye = 2.0 * near * far / (far + near - z * (far - near));
    return eye / max(dot(dir, camForwardTime.xyz), 1.0e-3);
}

vec3 toLocal(vec3 v) {
    return vec3(v.x * v_yaw.x + v.z * v_yaw.y, v.y, -v.x * v_yaw.y + v.z * v_yaw.x);
}

vec3 toWorld(vec3 v) {
    return vec3(v.x * v_yaw.x - v.z * v_yaw.y, v.y, v.x * v_yaw.y + v.z * v_yaw.x);
}

void main() {
    vec3 dir = normalize(v_rel);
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
    float entryDist = max(t0, depthRange.x * 2.0);
    float nearVisible = smoothstep(2.0, 16.0, entryDist);
    float optical = (t1c - t0) * v_shade.z * v_shade.z * nearVisible;
#ifdef THICKNESS
    out_main = vec4(optical, 0.0, 0.0, 0.0);
#else
    if (v_shade.z < 0.45 || nearVisible < 0.5) discard;
    float tEntry = max(t0, depthRange.x * 2.0);
    vec3 hit = dir * tEntry;
    vec3 local;
    if (enter == tNear.x) local = vec3(-sign(d.x), 0.0, 0.0);
    else if (enter == tNear.y) local = vec3(0.0, -sign(d.y), 0.0);
    else local = vec3(0.0, 0.0, -sign(d.z));
    vec3 n = enter <= 0.0 ? -dir : toWorld(local);
    float height = clamp((hit.y - v_heap.y) / max(v_heap.w, 1.0), 0.0, 1.0);
    vec3 core = vec3(v_heap.x, v_heap.y + v_heap.w * 0.45, v_heap.z);
    float facing = dot(n, normalize(hit - core));
    float ao = v_shade.x * mix(0.78, 1.0, smoothstep(-0.6, 0.5, facing));
    float horizontal = length(hit.xz);
    float far = smoothstep(fade.x * 0.68, fade.x * 0.98, horizontal);
    vec4 clip = viewProj * vec4(hit, 1.0);
    float plane = smoothstep(depthRange.y * 0.78, depthRange.y * 0.97, clip.w);
    float fog = max(fade.w, smoothstep(fade.y, fade.z, length(hit)));
    float fadeOut = max(max(far, plane), fog);
    float ndcDepth = clip.z / clip.w;
    gl_FragDepth = clamp(depthRange.w > 0.5 ? ndcDepth : ndcDepth * 0.5 + 0.5, 0.0, 1.0);
    out_main = vec4(n * 0.5 + 0.5, height);
    out_detail = vec4(ao, fadeOut, v_shade.y, misc.z / 3.0);
#endif
}
