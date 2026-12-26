#version 120
// The inside of the world, seen where the World Slash went through.
varying vec2 vAt;

void main() {
	vAt = gl_MultiTexCoord0.xy;
	gl_Position = ftransform();
}
