#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ColorShiftConfig {
    float ShiftIntensity;
    float Time;
    float Radius;
    vec3 TintColor;
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 src = texture(InSampler, texCoord);
    float dist = length(texCoord - vec2(0.5, 0.5));
    float wave = 0.04 * sin(Time * 6.0 + dist * 8.0);

    // Araki stylized magenta-cyan-gold hue rotation + contrast punch
    vec3 araki = vec3(
        dot(src.rgb, vec3(0.45 + wave, 0.15, 0.55 - wave)),
        dot(src.rgb, vec3(0.15, 0.72, 0.25 + wave)),
        dot(src.rgb, vec3(0.50 - wave, 0.18, 0.48 + wave))
    ) * TintColor;
    float luma = dot(araki, vec3(0.3, 0.59, 0.11));
    araki = clamp((araki - luma) * 1.65 + luma * 1.06, 0.0, 1.0);

    float vig = mix(1.0, smoothstep(0.95, 0.22, dist), clamp(Radius, 0.0, 1.0));
    vec3 outCol = mix(src.rgb, araki, ShiftIntensity) * mix(0.65, 1.0, vig);
    fragColor = vec4(clamp(outCol, 0.0, 1.0), 1.0);
}
