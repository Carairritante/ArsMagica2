#version 120
// The living world made of blocks: each one flies in and settles as the front passes by.
attribute vec3 aPos;
attribute vec2 aUv;
attribute vec4 aColor, aInfo;   // info: corner of the face, crack, face (0-5) + 8 lamp + 16 water
uniform mat4 uView, uProj;
uniform float uFront, uSize, uTime;
varying vec3 vPos, vNormal;
varying vec2 vUv, vCorner;
varying vec4 vColor;
varying float vCrack, vNew, vLamp, vWater;

void main() {
	float f = aInfo.w;
	vWater = step(15.5, f); f -= 16. * vWater;
	vLamp = step(7.5, f); f -= 8. * vLamp;
	float s = 1. - 2. * mod(f, 2.);
	vec3 n, u, v;
	if (f < 1.5) { n = vec3(1., 0., 0.); u = vec3(0., 1., 0.); v = vec3(0., 0., 1.); }
	else if (f < 3.5) { n = vec3(0., 1., 0.); u = vec3(0., 0., 1.); v = vec3(1., 0., 0.); }
	else { n = vec3(0., 0., 1.); u = vec3(1., 0., 0.); v = vec3(0., 1., 0.); }
	n *= s;
	vec3 cell = aPos - uSize * (n * .5 + (aInfo.x - .5) * u + (aInfo.y - .5) * v), out3 = normalize(cell);
	float luck = fract(sin(dot(floor(cell / uSize), vec3(12.9898, 78.233, 37.719))) * 43758.5453);
	float angle = acos(clamp(-out3.y, -1., 1.)), here = clamp((uFront - angle - luck * .22) * 5., 0., 1.);
	float rest = 1. - here;
	vec3 p = cell + (aPos - cell) * smoothstep(0., .35, here) + out3 * rest * rest * (20. + 70. * luck);
	vPos = p; vNormal = n; vUv = aUv; vCorner = aInfo.xy; vColor = aColor; vCrack = aInfo.z / 255.; vNew = rest;
	gl_Position = here <= 0. ? vec4(2., 2., 2., 1.) : uProj * uView * vec4(p, 1.);
}
