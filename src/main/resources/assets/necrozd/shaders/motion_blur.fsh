#version 150
uniform sampler2D SceneTexture;
uniform sampler2D DepthTexture;
uniform sampler2D HistoryTexture;
uniform vec2 TexelSize;
uniform mat4 PrevViewProj;
uniform mat4 InvViewProj;
uniform float HistoryValid;
uniform float BlurStrength;
uniform float ScreenOriginTop;
uniform float OriginTop;
in vec2 TexCoord;
out vec4 fragColor;
void main(){
    vec2 uv=TexCoord;
    if(abs(ScreenOriginTop-OriginTop)>0.5)uv.y=1.0-uv.y;
    vec4 current=texture(SceneTexture,uv);
    float depth=texture(DepthTexture,uv).r;
    if(HistoryValid<0.5||depth>=0.99999||BlurStrength<=0.001){fragColor=current;return;}
    vec4 clip=vec4(uv*2.0-1.0,depth*2.0-1.0,1.0);
    vec4 worldPosition=InvViewProj*clip;
    worldPosition/=max(abs(worldPosition.w),0.00001);
    vec4 previousClip=PrevViewProj*worldPosition;
    if(previousClip.w<=0.00001){fragColor=current;return;}
    vec2 previousUv=previousClip.xy/previousClip.w*0.5+0.5;
    if(abs(ScreenOriginTop-OriginTop)>0.5)previousUv.y=1.0-previousUv.y;
    if(previousUv.x<0.001||previousUv.y<0.001||previousUv.x>0.999||previousUv.y>0.999){
        fragColor=current;return;
    }
    vec2 velocity=previousUv-uv;
    float velocityAmount=clamp(length(velocity)*48.0,0.0,1.0);
    vec3 accumulated=current.rgb;
    float totalWeight=1.0;
    for(int i=1;i<=4;i++){
        float t=float(i)*0.25;
        vec2 jitter=TexelSize*vec2(float(i)-2.5,0.0)*0.15;
        vec2 sampleUv=clamp(mix(uv,previousUv,t)+jitter,vec2(0.001),vec2(0.999));
        vec3 sampleColor=texture(HistoryTexture,sampleUv).rgb;
        float weight=1.0-t*0.45;
        accumulated+=sampleColor*weight;
        totalWeight+=weight;
    }
    vec3 blurred=accumulated/totalWeight;
    float blendAmount=clamp(BlurStrength*velocityAmount,0.0,0.82);
    fragColor=vec4(mix(current.rgb,blurred,blendAmount),current.a);
}
