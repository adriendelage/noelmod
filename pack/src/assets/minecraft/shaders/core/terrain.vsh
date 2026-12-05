#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:fog.glsl>
#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>
#include <minecraft:terrainglobals.glsl>
#ifndef MULTIDRAW_TERRAIN
    #include <minecraft:chunksection.glsl>
#endif

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV2;
#ifdef MULTIDRAW_TERRAIN
layout(location = 4) in ivec3 ChunkPosition;
layout(location = 5) in float ChunkVisibility;
#endif

#ifndef OIT_ALPHA_ONLY
uniform sampler2D Sampler2;
#endif

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 vertexColor;
layout(location = 3) out vec2 texCoord0;
layout(location = 4) out float chunkVisibility;
layout(location = 5) out vec3 noelPos;
layout(location = 6) out float noelEau;
layout(location = 7) out vec3 noelMonde;

void main() {
    vec3 pos = Position + (ChunkPosition - CameraBlockPos) + CameraOffset;
    // NoelMod : position dans le monde (stable) pour le vent, les vagues et le scintillement
    vec3 monde = Position + vec3(ChunkPosition);
    float temps = GameTime * 1200.0; // ~secondes
    bool feuillage = Color.g > Color.r + 0.05 && Color.g > Color.b + 0.05;       // feuilles, herbes, lianes (teintées en vert par le biome)
    bool eau = Color.b > Color.r + 0.15 && Color.b > Color.g + 0.05;              // eau (teintée en bleu)
    // surcouches du pack (neige / guirlandes posées sur les feuilles) : légèrement décalées de la grille, elles suivent le feuillage
    vec3 ecart = abs(fract(Position + 0.5) - 0.5);
    bool surcouche = ecart.x > 0.0008 && ecart.x < 0.004 && ecart.y > 0.0008 && ecart.y < 0.004 && ecart.z > 0.0008 && ecart.z < 0.004;
    if (feuillage || surcouche) {
        float phase = dot(monde, vec3(0.37, 0.21, 0.29));
        float rafale = 0.6 + 0.4 * sin(temps * 0.35 + monde.x * 0.05 + monde.z * 0.04);
        pos.x += sin(temps * 1.7 + phase) * 0.045 * rafale;
        pos.z += cos(temps * 1.3 + phase * 1.3) * 0.035 * rafale;
        pos.y += sin(temps * 2.1 + phase * 0.7) * 0.012 * rafale;
    } else if (eau && fract(Position.y) > 0.5) {
        // houle douce, qui s'aplatit au loin (évite le scintillement des grandes étendues)
        float calme = 1.0 - smoothstep(24.0, 64.0, length(pos));
        pos.y += (sin(temps * 1.4 + monde.x * 0.8 + monde.z * 0.6) + sin(temps * 1.1 - monde.x * 0.5 + monde.z * 0.9)) * 0.018 * calme - 0.05;
    }
    gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);

    sphericalVertexDistance = fog_spherical_distance(pos);
    cylindricalVertexDistance = fog_cylindrical_distance(pos);
    #ifndef OIT_ALPHA_ONLY
    vertexColor = Color * sample_lightmap(Sampler2, UV2);
    #else
    vertexColor = Color;
    #endif
    texCoord0 = UV0;
    noelPos = pos;
    // l'eau est teintée en bleu par le biome (l'herbe/feuillage en vert, le reste en blanc)
    noelEau = eau ? 1.0 : 0.0;
    noelMonde = monde;

    const float chunkFullyVisibleRange = 16.0;
    float dist = length(pos);
    chunkVisibility = mix(1.0, ChunkVisibility, clamp((dist - chunkFullyVisibleRange) / chunkFullyVisibleRange, 0.0, 1.0));
}
