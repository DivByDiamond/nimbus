#version 330
#ifdef THICKNESS
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Pos;
layout(location = 2) in vec4 Radius;
layout(location = 3) in vec4 Heap;
layout(location = 4) in vec4 Orient;
#else
layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Pos;
layout(location = 2) in vec4 Radius;
layout(location = 3) in vec4 Heap;
layout(location = 4) in vec4 Orient;
#endif

layout(std140) uniform CloudPuff {
    mat4 viewProj;
    vec4 fade;
    vec4 origin;
    vec4 depthRange;
    vec4 camForwardTime;
    vec4 misc;
};

out vec3 v_rel;
flat out vec3 v_center;
flat out vec3 v_radius;
flat out vec2 v_yaw;
flat out vec4 v_heap;
flat out vec3 v_shade;

const float EVOLVE = 0.07;
const float GROW_BAND = 0.16;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    float seed = Radius.w;
    float cycle = 180.0 + 180.0 * seed;
    float strength = Pos.w + origin.w + EVOLVE * sin(camForwardTime.w * 6.2831853 / cycle + seed * 6.2831853);
    float grow = smoothstep(Orient.w, Orient.w + GROW_BAND, strength);
    if (grow < 0.01) {
        gl_Position = vec4(2.0, 2.0, 2.0, 1.0);
        v_rel = vec3(0.0);
        v_center = vec3(0.0);
        v_radius = vec3(1.0);
        v_yaw = vec2(1.0, 0.0);
        v_heap = vec4(0.0, 0.0, 0.0, 1.0);
        v_shade = vec3(0.0);
        return;
    }
    vec3 heap = vec3(Heap.x, Heap.y, Heap.z) + origin.xyz;
    vec3 c = Pos.xyz + origin.xyz;
    c.xz = heap.xz + (c.xz - heap.xz) * mix(0.85, 1.0, grow);
    c.y = heap.y + (c.y - heap.y) * mix(0.80, 1.0, grow);
    vec3 r = Radius.xyz * mix(0.70, 1.0, grow);
    float drop = dot(c.xz, c.xz) * misc.x;
    c.y -= drop;
    heap.y -= drop;
    vec3 local = Position * 2.02 * r;
    vec2 yaw = Orient.xy;
    vec3 world = vec3(local.x * yaw.x - local.z * yaw.y, local.y, local.x * yaw.y + local.z * yaw.x);
    v_rel = c + world;
    v_center = c;
    v_radius = r;
    v_yaw = yaw;
    v_heap = vec4(heap.x, heap.y, heap.z, Heap.w);
    v_shade = vec3(Orient.z, hash12(floor((Pos.xz - Heap.xz) * 4.0) + vec2(seed * 97.0)), grow);
    gl_Position = viewProj * vec4(v_rel, 1.0);
}
