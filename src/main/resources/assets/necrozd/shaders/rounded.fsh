#version 150
in vec2 Local;
out vec4 fragColor;
uniform vec2 Size;
uniform float Radius;
uniform float BorderWidth;
uniform float Softness;
uniform vec4 TopLeft;
uniform vec4 TopRight;
uniform vec4 BottomLeft;
uniform vec4 BottomRight;
uniform vec4 Outline;
uniform vec4 Shadow;
uniform float ShadowSoftness;
float roundedBoxDistance(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}
void main() {
    vec2 halfSize = Size * 0.5;
    vec2 local = Local - vec2(ShadowSoftness);
    float d = roundedBoxDistance(local - halfSize, halfSize, Radius);
    float aa = max(fwidth(d), Softness);
    float coverage = 1.0 - smoothstep(-aa, aa, d);
    float inner = 1.0 - smoothstep(-aa, aa, d + BorderWidth);
    float border = max(0.0, coverage - inner);
    float gx = clamp(local.x / max(Size.x, 1.0), 0.0, 1.0);
    float gy = clamp(local.y / max(Size.y, 1.0), 0.0, 1.0);
    vec4 top = mix(TopLeft, TopRight, gx);
    vec4 bottom = mix(BottomLeft, BottomRight, gx);
    vec4 fill = mix(top, bottom, gy);
    vec4 color = fill * inner + Outline * border;
    if (Shadow.a > 0.0 && ShadowSoftness > 0.0) {
        float shadowCoverage = 1.0 - smoothstep(0.0, ShadowSoftness, d + ShadowSoftness * 0.35);
        color = color + Shadow * shadowCoverage * (1.0 - coverage);
    }
    fragColor = color;
}
