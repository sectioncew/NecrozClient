#version 150
uniform sampler2D WetTexture;
uniform sampler2D DepthTexture;
uniform vec2 TexelSize;
uniform float NearPlane;
uniform float FarPlane;
in vec2 TexCoord;
out vec4 fragColor;
float linearZ(float depthValue){
    float ndcZ=depthValue*2.0-1.0;
    return (2.0*NearPlane*FarPlane)/(FarPlane+NearPlane-ndcZ*(FarPlane-NearPlane));
}
void main(){
    vec2 uv=clamp(TexCoord,vec2(0.001),vec2(0.999));
    float centerDepth=linearZ(texture(DepthTexture,uv).r);
    vec2 h=TexelSize*0.5;
    vec2 offsets[4]=vec2[4](vec2(-h.x,-h.y),vec2(h.x,-h.y),vec2(-h.x,h.y),vec2(h.x,h.y));
    vec3 sum=vec3(0.0);
    float total=0.0;
    for(int i=0;i<4;i++){
        vec2 sampleUv=clamp(uv+offsets[i],vec2(0.001),vec2(0.999));
        float sampleDepth=linearZ(texture(DepthTexture,sampleUv).r);
        float weight=exp(-abs(sampleDepth-centerDepth)*0.08);
        sum+=texture(WetTexture,sampleUv).rgb*weight;
        total+=weight;
    }
    vec4 center=texture(WetTexture,uv);
    fragColor=vec4(sum/max(total,0.0001),center.a);
}
