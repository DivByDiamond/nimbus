#version 330
#extension GL_ARB_separate_shader_objects : require
#include <nimbus:clouds_lighting.glsl>
layout(location = 0) in vec3 v_dir;
layout(location = 0) out vec4 out_color;
layout(std140) uniform CloudShading {
    mat4 viewProj;
    vec4 lightDir;
    vec4 sun;
    vec4 skyTop;
    vec4 skyBottom;
    vec4 haze;
    vec4 params;
    vec4 misc;
    vec4 misc2;
};
uniform sampler2D u_surface;
uniform sampler2D u_detail;
uniform sampler2D u_thickness;
uniform sampler2D u_depth;
void main() {
    if (misc.z > 0.0) {
        vec3 ambient = mix(skyBottom.rgb, skyTop.rgb, 0.6);
        vec3 hazeColor = ambient * (0.52 + 0.40 * params.z) + sun.rgb * 0.40 * (1.0 - 0.3 * params.z);
        out_color = vec4(mix(hazeColor, haze.rgb, 0.25), 0.94 * misc.z * (1.0 - misc.y));
#ifndef NO_DEPTH_OUTPUT
        gl_FragDepth = misc2.x > 0.5 ? 0.0 : 1.0;
#endif
        return;
    }
    vec2 cloudPos = gl_FragCoord.xy / misc.x;
    float tau = texture(u_thickness, cloudPos / vec2(textureSize(u_thickness, 0))).r;
    if (tau < 0.02) discard;
    ivec2 last = textureSize(u_surface, 0) - 1;
    ivec2 corner = ivec2(floor(cloudPos - 0.5));
    ivec2 px = clamp(ivec2(cloudPos), ivec2(0), last);
    vec4 surface = texelFetch(u_surface, px, 0);
    for (int i = 0; i < 4 && surface == vec4(0.0); i++) {
        px = clamp(corner + ivec2(i & 1, i >> 1), ivec2(0), last);
        surface = texelFetch(u_surface, px, 0);
    }
    if (surface == vec4(0.0)) discard;
    vec4 detail = texelFetch(u_detail, px, 0);
    float h = surface.a;
    float exposure = detail.r > 0.0 ? detail.r : 0.85;
    float fade = detail.g;
    float variance = detail.b;
    float band = detail.a * 3.0;
    vec3 V = normalize(v_dir);
    vec3 n = normalize(surface.rgb * 2.0 - 1.0);
    vec4 shaded = clouds_shade(V, n, h, tau, exposure, fade, variance, band, lightDir.rgb, sun.rgb,
        skyTop.rgb, skyBottom.rgb, haze.rgb, params, misc2.y, misc.w);
    if (shaded.a <= 0.0) discard;
    out_color = shaded;
#ifndef NO_DEPTH_OUTPUT
    gl_FragDepth = texelFetch(u_depth, px, 0).r;
#endif
}
