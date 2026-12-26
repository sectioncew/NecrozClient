#version 150
uniform vec2 ScreenSize;
uniform float Strength;
out vec4 fragColor;
float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
void main() {
    vec2 uv = gl_FragCoord.xy / max(ScreenSize, vec2(1.0));
    vec2 centered = (uv - 0.5) * vec2(1.0, ScreenSize.y / max(ScreenSize.x, 1.0));
    float edge = smoothstep(0.24, 0.86, dot(centered, centered));
    float dither = (hash12(gl_FragCoord.xy) - 0.5) * (1.0 / 255.0);
    float alpha = clamp(edge * Strength + dither, 0.0, 0.72);
    fragColor = vec4(0.0, 0.0, 0.0, alpha);
}
