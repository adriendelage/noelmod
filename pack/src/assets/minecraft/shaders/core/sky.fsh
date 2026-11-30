#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

// ===== NoelMod : rendu « réaliste » (étalonnage filmique, hiver, perspective atmosphérique, vignette) =====
vec3 noel_grade(vec3 c) {
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(vec3(l), c, 1.10);                                   // un peu plus de saturation
    c = mix(c, c * c * (3.0 - 2.0 * c), 0.28);                  // courbe en S (contraste doux)
    c *= mix(vec3(0.94, 0.98, 1.06), vec3(1.04, 1.01, 0.96), smoothstep(0.15, 0.85, l)); // ombres froides, lumières chaudes
    float l2 = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = mix(c, vec3(l2) * vec3(0.93, 0.98, 1.08), 0.10);        // touche hivernale
    return clamp(c, 0.0, 1.0);
}
vec3 noel_vignette(vec3 c, vec2 fragCoord, vec2 screen) {
    vec2 uv = fragCoord / max(screen, vec2(1.0));
    float v = length((uv - 0.5) * vec2(1.0, 0.8));
    return c * (1.0 - 0.32 * smoothstep(0.42, 0.85, v));
}


layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec3 noelDir;

// ===== NoelMod : ciel nocturne (aurores boréales, nébuleuse, étoiles filantes) =====
float noel_h21(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noel_bruit(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(noel_h21(i), noel_h21(i + vec2(1.0, 0.0)), f.x), mix(noel_h21(i + vec2(0.0, 1.0)), noel_h21(i + vec2(1.0)), f.x), f.y);
}
float noel_fbm(vec2 p) {
    float s = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) { s += a * noel_bruit(p); p = p * 2.03 + vec2(1.7, 9.2); a *= 0.5; }
    return s;
}
vec3 noel_cielNuit(vec3 dir, float nuit, float t) {
    vec3 ajout = vec3(0.0);
    if (dir.y <= 0.02 || nuit <= 0.0) return ajout;
    vec2 plan = dir.xz / dir.y;                       // projection sur un plan au-dessus du joueur
    float horizon = smoothstep(0.02, 0.25, dir.y);
    // Aurores boréales : rideaux ondulants verts → violets
    vec3 aurore = vec3(0.0);
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        vec2 q = plan * (0.55 + fi * 0.06) + vec2(t * 0.015, fi * 0.37);
        float onde = sin(q.x * 1.3 + noel_bruit(q * 0.7 + t * 0.03) * 3.0) * 0.5;
        float rideau = 1.0 - abs(q.y * 0.8 - onde - 0.6);
        rideau = smoothstep(0.75, 1.0, rideau) * (0.5 + 0.5 * noel_bruit(vec2(q.x * 3.0, t * 0.2 + fi)));
        aurore += mix(vec3(0.15, 1.0, 0.55), vec3(0.65, 0.3, 1.0), fi / 5.0) * rideau * (1.0 - fi * 0.12);
    }
    ajout += aurore * 0.28 * horizon * (1.0 - smoothstep(0.75, 1.0, dir.y));
    // Nébuleuse : voile coloré très léger
    float n = noel_fbm(plan * 0.45 + vec2(3.1, 7.4));
    ajout += mix(vec3(0.25, 0.1, 0.45), vec3(0.05, 0.2, 0.4), noel_bruit(plan * 0.3)) * smoothstep(0.45, 0.9, n) * 0.12 * horizon;
    // Étoile filante toutes les ~12 s
    float periode = 12.0;
    float k = floor(t / periode);
    float local = t - k * periode;
    if (local < 1.0) {
        vec2 depart = vec2(noel_h21(vec2(k, 1.0)), noel_h21(vec2(k, 2.0))) * 4.0 - 2.0;
        vec2 sens = normalize(vec2(noel_h21(vec2(k, 3.0)) - 0.5, -0.6));
        vec2 tete = depart + sens * local * 2.5;
        vec2 d = plan - tete;
        float le_long = clamp(dot(d, -sens), 0.0, 0.9);
        float travers = length(d + sens * le_long);
        float trainee = (1.0 - le_long / 0.9) * smoothstep(0.025, 0.0, travers);
        ajout += vec3(1.0, 0.95, 0.85) * trainee * (1.0 - local) * horizon;
    }
    return ajout * nuit;
}

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 ciel = vec4(mix(ColorModulator.rgb, ColorModulator.rgb * vec3(0.86, 0.95, 1.12), 0.45), ColorModulator.a);
    float nuit = 1.0 - smoothstep(0.04, 0.22, dot(ColorModulator.rgb, vec3(0.2126, 0.7152, 0.0722)));
    ciel.rgb += noel_cielNuit(normalize(noelDir), nuit, GameTime * 1200.0);
    fragColor = apply_fog(ciel, sphericalVertexDistance, cylindricalVertexDistance, 0.0, FogSkyEnd, FogSkyEnd, FogSkyEnd, FogColor);
    fragColor.rgb = noel_vignette(noel_grade(fragColor.rgb), gl_FragCoord.xy, ScreenSize);
}
