#version 150
in vec3 vRay;
in vec2 TexCoord;
uniform vec3 FirstColor;
uniform vec3 SecondColor;
uniform vec4 TimeIntensity;
uniform int Mode;
out vec4 fragColor;

float hash21(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float noise2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i), b = hash21(i + vec2(1.0,0.0));
    float c = hash21(i + vec2(0.0,1.0)), d = hash21(i + vec2(1.0,1.0));
    return mix(mix(a,b,f.x),mix(c,d,f.x),f.y);
}
float fbm(vec2 p) {
    float value = 0.0, amplitude = 0.5;
    for (int i=0;i<4;i++) {
        value += noise2(p) * amplitude;
        p = p * 2.03 + vec2(13.1,7.7);
        amplitude *= 0.48;
    }
    return value;
}
vec3 skyColor(vec3 d, float t) {
    float h = clamp(d.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 base = mix(FirstColor * 0.24, SecondColor, smoothstep(0.0,0.95,h));
    vec2 p = d.xz / max(0.24 + abs(d.y),0.24);
    if (Mode == 0) {
        float wave = sin(p.x * 7.0 + t * 0.22 + fbm(p * 2.0) * 3.0);
        float curtain = smoothstep(0.18,0.82,fbm(p * vec2(3.2,1.2) + vec2(t*0.015,0.0)));
        float band = exp(-abs(d.y - 0.24 - wave * 0.12) * 13.0) * curtain;
        base += vec3(0.08,0.55,0.34) * band * 1.35;
    } else if (Mode == 1) {
        vec2 starCell = floor(p * 95.0);
        float stars = step(0.992, hash21(starCell));
        float nebula = fbm(p * 2.6 + vec2(t*0.004,0.0));
        base = mix(vec3(0.006,0.009,0.035), vec3(0.22,0.12,0.38), nebula * 0.75);
        base += vec3(0.65,0.78,1.0) * stars * (0.35 + 0.65 * hash21(starCell + 2.0));
    } else if (Mode == 2) {
        float aurora = fbm(p * vec2(2.2,0.9) + vec2(t*0.01,0.0));
        float ribbons = exp(-abs(d.y - 0.28 - sin(p.x*4.0+t*0.08)*0.10)*18.0);
        base += vec3(0.04,0.42,0.24) * ribbons * smoothstep(0.35,0.78,aurora);
        base += vec3(0.02,0.08,0.14) * (1.0-h);
    } else if (Mode == 3) {
        float cloud = fbm(p * 2.4 + vec2(t*0.006,-t*0.004));
        float detail = fbm(p * 6.0 + cloud);
        float mass = smoothstep(0.42,0.82,cloud*0.72+detail*0.35);
        base = mix(vec3(0.25,0.28,0.32),vec3(0.055,0.065,0.085),h);
        base += vec3(0.30,0.31,0.33) * mass * (0.5 + 0.5*h);
    } else {
        float plasma = fbm(p * 2.1 + vec2(sin(t*0.06),cos(t*0.05)));
        float swirl = sin(p.x*5.0 + p.y*3.0 + t*0.12 + plasma*5.0);
        base = mix(FirstColor,SecondColor,0.5+0.5*swirl);
        base += vec3(0.24,0.10,0.32) * plasma;
    }
    return clamp(base,0.0,1.0);
}
void main() {
    vec3 direction = normalize(vRay);
    float horizon = smoothstep(-0.16,0.035,direction.y);
    if (horizon <= 0.001) discard;
    vec3 color = skyColor(direction,TimeIntensity.x);
    float dither = (hash21(gl_FragCoord.xy)-0.5) / 255.0;
    color = clamp(color + dither,0.0,1.0);
    float alpha = horizon * clamp(TimeIntensity.y,0.0,1.0);
    fragColor = vec4(color,alpha);
}
