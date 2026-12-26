#version 120
// The Mana Shield around the whole world: a flat ball that sinks where the planet leans on it.
attribute vec2 aAt;
uniform mat4 uView, uProj;
uniform vec4 uAt, uPlanet, uShape;   // place and width; planet; height above, below, how much is closed, time
varying vec3 vPos;
varying vec2 vWay;
varying float vArc, vPress;

void main() {
	float s = sin(aAt.x), c = cos(aAt.x), w = uAt.w;
	vWay = vec2(cos(aAt.y), sin(aAt.y));
	vec3 p = vec3(vWay.x * s, c * (c > 0. ? uShape.x : uShape.y), vWay.y * s) * w;
	vPress = 0.;
	vec2 d = p.xz - uPlanet.xz;
	float left = uPlanet.w * uPlanet.w - dot(d, d);
	if (c > 0. && left > 0.) {
		float y = uPlanet.y - sqrt(left), k = 9., h = max(k - abs(p.y - y), 0.) / k;
		vPress = clamp((p.y - y) / 14., -1., 1.) * .5 + .5;
		p.y = min(p.y, y) - h * h * k * .25;
	}
	vPos = p + uAt.xyz;
	vArc = aAt.x;
	gl_Position = uProj * uView * vec4(vPos, 1.);
}
