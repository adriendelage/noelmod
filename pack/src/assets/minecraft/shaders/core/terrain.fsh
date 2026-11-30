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
    // Eau : reflet du ciel plus fort en regard rasant (Fresnel) et un peu plus opaque au loin
    if (noelEau > 0.5) {
        vec3 n = normalize(cross(dFdx(noelPos), dFdy(noelPos)));
        float tt = GameTime * 1200.0;
        n = normalize(n + vec3(sin(noelMonde.x * 3.1 + tt * 2.0) * 0.07 + sin(noelMonde.z * 5.3 - tt * 1.4) * 0.04, 0.0,
                               cos(noelMonde.z * 2.7 + tt * 1.7) * 0.07 + cos(noelMonde.x * 4.6 + tt * 1.2) * 0.04));
        float fresnel = pow(1.0 - abs(dot(n, normalize(-noelPos))), 4.0);
        color.rgb = mix(color.rgb, FogColor.rgb * 1.1, clamp(fresnel * 0.75, 0.0, 0.75));
        color.a = mix(color.a, 1.0, fresnel * 0.6);
        // éclats de lumière sur les vaguelettes
        float eclat = fract(sin(dot(floor(noelMonde.xz * 8.0 + floor(tt * 3.0)), vec2(12.9898, 78.233))) * 43758.5453);
        if (eclat > 0.992) color.rgb += vec3(0.25) * fresnel * 2.0;
    }
    // Neige qui scintille
    float luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));
    if (luma > 0.78) {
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
    if (maxc > 0.82 && sat > 0.35) color.rgb += (color.rgb - 0.5) * 0.18 * smoothstep(0.82, 1.0, maxc);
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
