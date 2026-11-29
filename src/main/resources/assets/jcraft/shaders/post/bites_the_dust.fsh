#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BtdConfig {
    float RewindTint;
    float Radius;
    float Time;
    vec3 TintColor;
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 delta = texCoord - vec2(0.5, 0.5);
    float dist = length(delta);
    float ringBand = Radius > 0.001
            ? exp(-pow((dist - clamp(Radius * 0.5, 0.0, 0.9)) * 11.0, 2.0))
            : 0.0;
    vec2 uv = clamp(texCoord - delta * ringBand * 0.035 * sin(Time * 20.0), 0.001, 0.999);

    vec4 src = texture(InSampler, uv);
    float luma = dot(src.rgb, vec3(0.299, 0.587, 0.114));
    vec3 duo = mix(TintColor, vec3(1.0, 0.86, 0.42), clamp(luma * 1.2 + ringBand * 0.25, 0.0, 1.0));
    vec3 outCol = mix(src.rgb, duo, clamp(RewindTint + ringBand * 0.2, 0.0, 1.0));
    fragColor = vec4(clamp(outCol, 0.0, 1.0), 1.0);
}
