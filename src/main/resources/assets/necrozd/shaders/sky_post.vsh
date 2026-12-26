#version 150
in vec2 Position;
uniform mat4 InvViewProj;
out vec3 vRay;
out vec2 TexCoord;
uniform vec3 CameraPosition;
void main() {
    gl_Position = vec4(Position, 0.999999, 1.0);
    TexCoord = Position * 0.5 + 0.5;
    vec4 farPoint = InvViewProj * vec4(Position, 1.0, 1.0);
    vRay = normalize(farPoint.xyz / max(abs(farPoint.w), 0.000001) * sign(farPoint.w) - CameraPosition);
}
