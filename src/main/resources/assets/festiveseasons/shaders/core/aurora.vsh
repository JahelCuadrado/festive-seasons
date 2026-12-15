#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>

// Festive Seasons northern lights: a static mesh of curtains (NorthernLights#buildMesh), animated
// here from GameTime (a 24000-tick cycle, so every rate below is a whole number of turns per cycle
// and never jumps when the cycle wraps).

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;

layout(location = 0) out vec4 vertexColor;

const float TURN = 6.2831853;

void main() {
    float along = atan(Position.x, -Position.z);
    float time = GameTime * TURN;
    // Folds drifting slowly along the curtain (24 s and 40 s waves).
    float fold = sin(along * 6.0 + time * 50.0) * 0.035 + sin(along * 11.0 - time * 30.0) * 0.015;
    vec3 position = vec3(Position.xz * (1.0 + fold), Position.y).xzy;
    position.y = Position.y + sin(along * 4.0 + time * 30.0) * 3.0;
    // Brightness ripples running along the curtain (10 s wave).
    float shimmer = 0.62 + 0.38 * sin(along * 15.0 - time * 120.0);
    gl_Position = ProjMat * ModelViewMat * vec4(position, 1.0);
    vertexColor = vec4(Color.rgb, Color.a * shimmer);
}
