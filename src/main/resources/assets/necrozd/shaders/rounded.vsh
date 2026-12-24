#version 150
in vec2 Position;
uniform vec4 Rect;
uniform vec2 Viewport;
out vec2 Local;
void main() {
    Local = Position * Rect.zw;
    vec2 pixel = Rect.xy + Local;
    vec2 clip = vec2(pixel.x / Viewport.x * 2.0 - 1.0,
                     1.0 - pixel.y / Viewport.y * 2.0);
    gl_Position = vec4(clip, 0.0, 1.0);
}
