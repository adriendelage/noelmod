#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:dynamictransforms.glsl>
#include <minecraft:globals.glsl>

layout(location = 0) in vec3 noelEtoile;

layout(location = 0) out vec4 fragColor;

void main() {
    // NoelMod : chaque étoile scintille à son rythme, avec une légère teinte (bleutée ou dorée)
    vec3 id = floor(noelEtoile * 0.08);
    float h = fract(sin(dot(id, vec3(12.9898, 78.233, 37.719))) * 43758.5453);
    float scint = 0.65 + 0.35 * sin(GameTime * 1200.0 * (1.5 + h * 3.0) + h * 40.0);
    vec3 teinte = mix(vec3(0.85, 0.92, 1.1), vec3(1.1, 1.0, 0.85), step(0.7, h));
    fragColor = vec4(ColorModulator.rgb * teinte * scint, ColorModulator.a);
}
