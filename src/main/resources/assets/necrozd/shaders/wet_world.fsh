#version 150
uniform sampler2D SceneTexture;
uniform sampler2D DepthTexture;
uniform vec2 TexelSize;
uniform float NearPlane;
uniform float FarPlane;
uniform float RainStrength;
uniform float WetStrength;
uniform float MaxDistance;
uniform mat4 Projection;
uniform mat4 InvProjection;
in vec2 TexCoord;
out vec4 fragColor;
float linearZ(float depthValue) {
    float ndcZ = depthValue * 2.0 - 1.0;
    return (2.0 * NearPlane * FarPlane) /
        (FarPlane + NearPlane - ndcZ * (FarPlane - NearPlane));
}
vec3 reconstructView(vec2 uv, float depthValue) {
    vec4 clip = vec4(uv * 2.0 - 1.0, depthValue * 2.0 - 1.0, 1.0);
    vec4 view = InvProjection * clip;
    return view.xyz / max(abs(view.w), 0.00001);
}
float hashNoise(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
vec3 bilateralColor(vec2 uv, float referenceDepth) {
    vec2 h = TexelSize * 0.5;
    vec2 offsets[4] = vec2[4](vec2(-h.x,-h.y),vec2(h.x,-h.y),vec2(-h.x,h.y),vec2(h.x,h.y));
    vec3 sum = vec3(0.0);
    float total = 0.0;
    for (int i=0;i<4;i++) {
        vec2 sampleUv = clamp(uv + offsets[i], vec2(0.001), vec2(0.999));
        float sampleDepth = linearZ(texture(DepthTexture, sampleUv).r);
        float weight = exp(-abs(sampleDepth-referenceDepth)*0.08);
        sum += texture(SceneTexture,sampleUv).rgb * weight;
        total += weight;
    }
    return sum / max(total,0.0001);
}
void main() {
    vec2 uv = clamp(TexCoord,vec2(0.001),vec2(0.999));
    vec4 base = texture(SceneTexture,uv);
    float depthValue = texture(DepthTexture,uv).r;
    if (depthValue>=0.99999 || RainStrength<=0.001 || WetStrength<=0.001) { fragColor=base; return; }
    float sceneDistance=linearZ(depthValue);
    vec3 viewPosition=reconstructView(uv,depthValue);
    vec3 dx=dFdx(reconstructView(uv+vec2(TexelSize.x,0.0),depthValue));
    vec3 dy=dFdy(reconstructView(uv+vec2(0.0,TexelSize.y),depthValue));
    vec3 normal=normalize(cross(dx,dy));
    if (normal.z>0.0) normal=-normal;
    vec3 viewDirection=normalize(viewPosition);
    vec3 reflected=normalize(reflect(viewDirection,normal));
    vec2 hitUv=uv;
    bool hit=false;
    float maxDistance=MaxDistance*(0.35+RainStrength*0.65);
    for (int step=1;step<=20;step++) {
        float travel=maxDistance*(float(step)/20.0);
        vec3 candidate=viewPosition+reflected*travel;
        if (candidate.z>=-NearPlane) break;
        vec4 projected=Projection*vec4(candidate,1.0);
        vec2 candidateUv=projected.xy/max(abs(projected.w),0.00001)*0.5+0.5;
        if (candidateUv.x<=0.002 || candidateUv.y<=0.002 || candidateUv.x>=0.998 || candidateUv.y>=0.998) break;
        float sampledDepth=linearZ(texture(DepthTexture,candidateUv).r);
        float rayDepth=-candidate.z;
        if (sampledDepth<FarPlane*0.999 && sampledDepth<=rayDepth+0.45 && sampledDepth>=rayDepth-0.12) {
            hit=true; hitUv=candidateUv; break;
        }
    }
    float fresnel=pow(1.0-clamp(abs(dot(normal,-viewDirection)),0.0,1.0),5.0);
    float noise=hashNoise(gl_FragCoord.xy*0.37);
    vec3 reflection=hit?bilateralColor(hitUv,sceneDistance):base.rgb;
    float reflectionWeight=hit?(0.08+fresnel*0.62)*RainStrength*WetStrength:0.0;
    float specular=(0.5+noise*0.5)*fresnel*RainStrength*WetStrength*0.08;
    vec3 soaked=base.rgb*(1.0-RainStrength*WetStrength*0.16);
    vec3 result=mix(soaked,reflection,clamp(reflectionWeight,0.0,0.72))+vec3(specular);
    float dither=(hashNoise(gl_FragCoord.xy)-0.5)*(2.0/255.0);
    fragColor=vec4(clamp(result+vec3(dither),0.0,1.0),base.a);
}
