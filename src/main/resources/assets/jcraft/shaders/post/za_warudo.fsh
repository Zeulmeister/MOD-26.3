#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform ZaWarudoConfig {
    float DesaturateAmount;
    float ChromaticShift;
    float VignetteStrength;
    float Radius;
    float Time;
    vec3 TintColor;
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 center = vec2(0.5, 0.5);
    vec2 delta = texCoord - center;
    float dist = length(delta);
    vec2 dir = dist > 0.0001 ? delta / dist : vec2(0.0);

    float waveRing = clamp(Radius / 96.0, 0.0, 1.0);
    float ringBand = waveRing > 0.001
            ? exp(-pow((dist - waveRing * 0.85) * 14.0, 2.0))
            : 0.0;

    float shift = ChromaticShift * (0.35 + dist * 1.4 + ringBand * 2.5);
    vec2 sampleUv = texCoord + dir * ringBand * 0.014 * sin(Time * 24.0 + dist * 30.0);
    float r = texture(InSampler, clamp(sampleUv + dir * shift, 0.001, 0.999)).r;
    float g = texture(InSampler, clamp(sampleUv, 0.001, 0.999)).g;
    float b = texture(InSampler, clamp(sampleUv - dir * shift, 0.001, 0.999)).b;
    vec3 col = vec3(r, g, b);

    float luma = dot(col, vec3(0.299, 0.587, 0.114));
    vec3 desat = vec3(luma) * TintColor;
    vec3 mixed = mix(col, desat, DesaturateAmount);

    if (ringBand > 0.01) {
        vec3 inverted = vec3(1.0) - mixed;
        mixed = mix(mixed, inverted, ringBand * 0.65);
    }

    float vig = smoothstep(0.95, 0.25, dist * (1.0 + VignetteStrength * 0.35));
    mixed *= mix(0.76, 1.04, vig);

    fragColor = vec4(clamp(mixed, 0.0, 1.0), 1.0);
}
