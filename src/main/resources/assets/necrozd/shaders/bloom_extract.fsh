#version 150
uniform sampler2D InputTexture;
uniform vec2 TexelSize;
uniform float Threshold;
in vec2 TexCoord;
out vec4 fragColor;

float luminance(vec3 color) {
    return dot(color, vec3(0.2126, 0.7152, 0.0722));
}

void main() {
    vec2 d = TexelSize * 0.5;
    vec3 c0 = texture(InputTexture, TexCoord + vec2(-d.x, -d.y)).rgb;
    vec3 c1 = texture(InputTexture, TexCoord + vec2( d.x, -d.y)).rgb;
    vec3 c2 = texture(InputTexture, TexCoord + vec2(-d.x,  d.y)).rgb;
    vec3 c3 = texture(InputTexture, TexCoord + vec2( d.x,  d.y)).rgb;
    vec3 color = (c0 + c1 + c2 + c3) * 0.25;
    float brightness = luminance(color);
    float knee = 0.22;
    float contribution = smoothstep(Threshold, Threshold + knee, brightness);
    fragColor = vec4(color * contribution, 1.0);
}
