#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:texture_sampling.glsl>
#include <minecraft:oit.glsl>
#include <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif

uniform sampler2D Sampler0;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 vertexColor;
layout(location = 3) in vec2 texCoord0;
layout(location = 4) in float chunkVisibility;
layout(location = 5) in vec3 noelPos;
layout(location = 6) in float noelEau;
layout(location = 7) in vec3 noelMonde;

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


#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    vec4 fogColor = vec4(FogColor.rgb * color.a, FogColor.a);
    #else
    vec4 fogColor = vec4(FogColor.rgb * vec3(0.94, 0.98, 1.05), FogColor.a);
    #endif
    return apply_fog(color, sphericalVertexDistance, cylindricalVertexDistance, FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, fogColor);
}

void main() {
    vec4 color = (UseRgss == 1 ? sampleRGSS(Sampler0, texCoord0, 1.0f / TextureSize) : sampleNearest(Sampler0, texCoord0, 1.0f / TextureSize)) * vertexColor;
    #ifndef OIT_ALPHA_ONLY
    color = mix(FogColor * vec4(1, 1, 1, color.a), color, chunkVisibility);
    #endif
    #ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
    #endif

    #ifndef OIT_ALPHA_ONLY
    // Eau : surface lisse et calme. Normale analytique tirée des mêmes vagues que terrain.vsh (pas de facettes),
    // relief estompé avec la distance (pas de moiré sur les grandes étendues), reflet du ciel doux en regard rasant.
    if (noelEau > 0.5) {
        float dist = length(noelPos);
        vec3 fn = normalize(cross(dFdx(noelPos), dFdy(noelPos)));
        vec3 v = normalize(-noelPos);
        vec3 n = fn;
        float tt = GameTime * 1200.0;
        if (abs(fn.y) > 0.6) {
            float a = tt * 1.4 + noelMonde.x * 0.8 + noelMonde.z * 0.6;
            float b = tt * 1.1 - noelMonde.x * 0.5 + noelMonde.z * 0.9;
            float k = 0.11 * (1.0 - smoothstep(12.0, 48.0, dist));
            n = normalize(vec3(-(0.8 * cos(a) - 0.5 * cos(b)) * k, 1.0, -(0.6 * cos(a) + 0.9 * cos(b)) * k));
            if (fn.y < 0.0) n = -n; // vue depuis le dessous
        }
        float fresnel = pow(1.0 - clamp(abs(dot(n, v)), 0.0, 1.0), 5.0);
        vec3 ciel = mix(FogColor.rgb, vec3(dot(FogColor.rgb, vec3(0.3333))), 0.25);
        color.rgb = mix(color.rgb, ciel, clamp(fresnel * 0.55, 0.0, 0.4));
        color.a = mix(color.a, 1.0, fresnel * 0.3);
        // quelques reflets lents et discrets, seulement près du joueur
        if (dist < 20.0) {
            vec2 cel = floor(noelMonde.xz * 3.0);
            float h = fract(sin(dot(cel, vec2(12.9898, 78.233))) * 43758.5453);
            float ph = fract(h * 13.0 + tt * 0.2);
            float tw = smoothstep(0.0, 0.5, ph) * (1.0 - smoothstep(0.5, 1.0, ph));
            if (h > 0.997) color.rgb += vec3(0.10) * tw * (1.0 - dist / 20.0);
        }
    }
    // Neige qui scintille
    float luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));
    if (noelEau < 0.5 && luma > 0.78) {
        vec3 cellule = floor(noelMonde * 16.0 + 0.001);
        float h = fract(sin(dot(cellule, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
        float t = fract(h * 7.0 + GameTime * 1200.0);
        if (h > 0.985) {
            color.rgb += vec3(0.35) * smoothstep(0.0, 0.5, t) * (1.0 - smoothstep(0.5, 1.0, t));
        }
    }
    // Lueur : les pixels très lumineux et saturés (lanternes, braises, lave...) débordent un peu
    float maxc = max(color.r, max(color.g, color.b));
    float sat = maxc - min(color.r, min(color.g, color.b));
    if (noelEau < 0.5 && maxc > 0.82 && sat > 0.35) color.rgb += (color.rgb - 0.5) * 0.18 * smoothstep(0.82, 1.0, maxc);
    color.rgb = noel_grade(color.rgb);
    // Perspective atmosphérique : les lointains se fondent dans l'air et se désaturent
    float loin = clamp(sphericalVertexDistance / max(FogRenderDistanceEnd, 1.0), 0.0, 1.0);
    float voile = loin * loin * 0.38;
    float lc = dot(color.rgb, vec3(0.2126, 0.7152, 0.0722));
    color.rgb = mix(mix(color.rgb, vec3(lc), voile), FogColor.rgb, voile);
    #endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    fragColor.rgb = noel_vignette(fragColor.rgb, gl_FragCoord.xy, ScreenSize);
    #endif
}
