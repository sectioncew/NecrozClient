#version 150
uniform sampler2D InputTexture;
uniform float Intensity;
in vec2 TexCoord;
out vec4 fragColor;

void main() {
    vec3 bloom = texture(InputTexture, TexCoord).rgb * Intensity;
    fragColor = vec4(bloom, 1.0);
}
