#version 110
varying vec2 vAt;

void main() {
    gl_Position = vec4(gl_Vertex.xy, 0.0, 1.0);
    vAt = gl_MultiTexCoord0.xy;
}
