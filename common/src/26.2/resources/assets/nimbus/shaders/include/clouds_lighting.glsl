// Shared cloud composite lighting. Included by both the 26.2 (#moj_import) and 26.3 (#include) shaders.

vec3 clouds_light(vec3 baseColor, float alpha, vec3 V, vec3 L, vec3 n, float h, float tau,
                  float exposure, float fade, float variance, float band, vec3 lightDir, vec3 sun,
                  vec3 skyTop, vec3 skyBottom, vec3 haze, vec4 params, float sunHeight, float bright) {
    float sigma = params.x;
    float grey = params.z;
    float sunset = params.w;
    float calm = 1.0 - grey;
    float lowPart = 1.0 - smoothstep(0.05, 0.40, h);
    vec3 shadeN = normalize(mix(n, vec3(0.0, -1.0, 0.0), lowPart * 0.40 * (1.0 - max(n.y, 0.0))));
    float up = shadeN.y * 0.5 + 0.5;
    vec3 ambient = mix(skyBottom, skyTop, clamp(0.30 + 0.25 * up + 0.40 * h, 0.0, 1.0));
    float ndl = dot(shadeN, L);
    float wrap = mix(clamp((ndl + 0.65) / 1.65, 0.0, 1.0), 0.5, grey * 0.8);
    float lit = smoothstep(-0.10 - 0.035 * band, 0.02, sunHeight) + (1.0 - step(-0.12, sunHeight));
    float direct = mix(0.62, 1.0, wrap) * clamp(lit, 0.0, 1.0);
    direct *= 1.0 - grey * 0.3 * smoothstep(4.0, 30.0, tau) * (1.0 - 0.5 * h);
    float thin = exp(-tau * sigma * 0.8);
    float g = 0.6;
    float g2 = g * g;
    float phase = (1.0 - g2) / (12.566 * pow(max(1.0 + g2 - 2.0 * g * dot(V, L), 1.0e-4), 1.5));
    float lining = phase * 4.0 * thin * calm;
    vec3 color = ambient * (0.52 + 0.40 * grey) + sun * (direct * 0.62 + lining * 0.30);
    float occlusion = clamp((1.0 - exposure) * 1.5, 0.0, 0.55);
    float belly = (1.0 - smoothstep(0.0, 0.40, h)) * smoothstep(0.2, -0.6, shadeN.y);
    color *= mix(vec3(1.0), vec3(0.89, 0.92, 0.99), clamp(occlusion + 0.5 * belly, 0.0, 1.0) * calm);
    color *= 1.0 + 0.07 * calm * smoothstep(0.55, 1.0, h) * max(ndl, 0.0);
    float side = 0.80 + 0.10 * abs(n.x);
    float tone = n.y >= 0.0 ? mix(side, 1.0, smoothstep(0.0, 0.9, n.y)) : mix(side, 0.72, smoothstep(0.0, 0.9, -n.y));
    color *= mix(1.0, tone, 0.85 * calm);
    color *= 1.0 - grey * (0.08 + 0.20 * belly + 0.08 * (1.0 - h));
    vec2 vh = normalize(V.xz + vec2(1.0e-4));
    vec2 lh = normalize(L.xz + vec2(1.0e-4));
    float sunSide = 0.5 + 0.5 * dot(vh, lh);
    float faceSun = clamp(ndl * 0.5 + 0.5, 0.0, 1.0);
    vec3 gold = vec3(1.00, 0.84, 0.52);
    vec3 orange = vec3(1.00, 0.66, 0.44);
    vec3 rose = vec3(0.98, 0.62, 0.70);
    vec3 lavender = vec3(0.68, 0.60, 0.86);
    float warmth = clamp(0.80 * sunSide + 0.35 * faceSun - 0.10, 0.0, 1.0);
    float lift = smoothstep(0.0, 1.0, 0.60 * h + 0.25 * faceSun + 0.45 * warmth * (1.0 - h));
    vec3 low = mix(lavender, rose, smoothstep(0.10, 0.70, warmth));
    vec3 high = mix(rose, mix(orange, gold, lift), smoothstep(0.25, 0.85, warmth));
    vec3 tint = mix(low, high, lift);
    tint = mix(tint, vec3(1.0), 0.10);
    float brightness = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(color, tint * (0.32 + 0.92 * brightness), sunset * 0.85 * calm);
    color *= 1.0 + (variance - 0.5) * 0.03 * calm;
    vec3 lifted = vec3(0.97, 0.98, 1.0) * mix(0.70, 1.0, smoothstep(0.30, 1.0, exposure));
    float storm = bright * (1.0 - smoothstep(0.22, 0.38, exposure));
    color = mix(mix(color, lifted, 0.65 * bright), color * (0.28 + 0.9 * exposure), storm);
    float horizon = pow(1.0 - clamp(abs(V.y), 0.0, 1.0), 4.0);
    color = mix(color, haze, horizon * 0.45);
    color = mix(color, haze, fade);
    return color;
}

vec4 clouds_shade(vec3 V, vec3 n, float h, float tau, float exposure, float fade, float variance,
                  float band, vec3 lightDir, vec3 sun, vec3 skyTop, vec3 skyBottom, vec3 haze,
                  vec4 params, float sunHeight, float bright) {
    float sigma = params.x;
    float alpha = params.y * (1.0 - exp(-tau * sigma));
    vec3 L = normalize(lightDir);
    vec3 color = clouds_light(vec3(0.0), alpha, V, L, normalize(n), h, tau, exposure, fade, variance, band,
        lightDir, sun, skyTop, skyBottom, haze, params, sunHeight, bright);
    alpha *= (1.0 - fade);
    return vec4(color, alpha);
}
