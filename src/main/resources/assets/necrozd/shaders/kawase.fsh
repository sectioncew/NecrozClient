#version 150
uniform sampler2D InputTexture;
uniform vec2 TexelSize;
uniform float Offset;
in vec2 TexCoord;
out vec4 fragColor;
void main() {
    vec2 d = TexelSize * Offset;
    vec4 color = texture(InputTexture, TexCoord + vec2(-d.x, -d.y));
    color += texture(InputTexture, TexCoord + vec2(d.x, -d.y));
    color += texture(InputTexture, TexCoord + vec2(-d.x, d.y));
    color += texture(InputTexture, TexCoord + vec2(d.x, d.y));
    fragColor = color * 0.25;
}
