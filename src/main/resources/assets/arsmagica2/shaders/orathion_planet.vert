#version 120
uniform mat4 uView, uProj;
uniform float uFar;
varying vec3 vPos;
varying vec2 vUv;

void main() {
	vPos = gl_Vertex.xyz; vUv = gl_MultiTexCoord0.xy;
	gl_FrontColor = gl_Color;
	gl_Position = uProj * uView * vec4(vPos, 1.);
	float w = gl_Position.w, near = (1. + uProj[2][2] - uProj[3][2] / uFar) * uFar;
	if (uFar > 0. && w > uFar) gl_Position.z = w - near;
}
