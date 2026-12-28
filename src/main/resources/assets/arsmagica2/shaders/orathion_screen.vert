#version 120
// One sheet. The outer radius stays at the casting height while the centre yields.
attribute vec2 aAt;
uniform mat4 uView, uProj;
uniform vec4 uAt, uShape; // rim centre and radius, then sag, relative radius, opening, time
varying vec3 vPos;
varying vec2 vPlane;

void main() {
    float r = aAt.x * uShape.y * uShape.z;
    vPlane = vec2(cos(aAt.y), sin(aAt.y)) * (r * uAt.w);
    float y = -uShape.x * max(0., 1. - r * r);
    vPos = uAt.xyz + vec3(vPlane.x, y, vPlane.y);
    gl_Position = uProj * uView * vec4(vPos, 1.);
}
