#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:oit.glsl>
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


layout(location = 0) in float vertexDistance;
layout(location = 1) in vec4 vertexColor;

#ifndef OIT_ALPHA_ONLY
layout(location = 0) out vec4 fragColor;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
    color = sampleColorForAccumulation(color);
    #endif
    return color;
}

void main() {
    vec4 color = vertexColor;
    color.rgb = noel_grade(color.rgb);
    color.a *= 0.85;
    #ifndef OIT_DEPTH_BOUNDS
    color.a *= 1.0f - linear_fog_value(vertexDistance, 0, FogCloudsEnd);
    #endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    fragColor = calculateFinalColor(color);
    #endif
}
