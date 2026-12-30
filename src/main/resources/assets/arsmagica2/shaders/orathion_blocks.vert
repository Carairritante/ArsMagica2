#version 120
// The living world made of blocks: each one flies in and settles as the front passes by.
attribute vec3 aPos;
attribute vec2 aUv;
attribute vec4 aColor, aInfo;   // info: corner of the face, crack, face (0-5) + 8 lamp + 16 water
uniform mat4 uView, uProj;
uniform float uFront, uSize, uTime;
// The World Slashes: planes, and for each one the gap it opened. PlanetCuts.move does the same sum for the inside.
uniform vec4 uCuts[6];
uniform vec2 uGaps[6];
uniform float uBurst;          // how far the shattered crust has flown
varying vec3 vPos, vNormal;
varying vec2 vUv, vCorner;
varying vec4 vColor;
varying float vCrack, vNew, vLamp, vWater, vEmber;

vec3 turned(vec3 p, vec3 by) {
	float angle = length(by);
	if (angle < .00001) return p;
	vec3 k = by / angle;
	return p * cos(angle) + cross(k, p) * sin(angle) + k * dot(k, p) * (1. - cos(angle));
}

float hash(vec3 p) { return fract(sin(dot(p, vec3(12.9898, 78.233, 37.719))) * 43758.5453); }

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
	// every block goes with its piece of the world, so the edges of a cut are made of blocks
	vec3 away = vec3(0.), lean = vec3(0.);
	for (int i = 0; i < 6; i++) {
		float half2 = (dot(cell, uCuts[i].xyz) < uCuts[i].w ? -.5 : .5) * uGaps[i].x;
		away += half2 * uCuts[i].xyz;
		lean += half2 * .5 / 320. * cross(uCuts[i].xyz, vec3(.36, .48, .8));
	}
	vEmber = 0.;
	if (uBurst > 0.) {
		// the crust breaks into plates, and each one flies and turns its own way
		vec3 plate = (floor(cell / 34.) + .5) * 34.;
		float one = hash(plate), two = hash(plate + 7.), three = hash(plate + 19.);
		vec3 way = normalize(plate) + .55 * (vec3(one, two, three) - .5);
		p = plate + turned((p - plate) * (1. - .45 * smoothstep(60., 360., uBurst)), (vec3(two, three, one) - .5) * uBurst * .028) + way * uBurst * (.5 + 1.6 * one * one);
		vEmber = smoothstep(0., 12., uBurst) * (.45 + .55 * two);
	}
	p = turned(p, lean) + away;
	gl_Position = here <= 0. ? vec4(2., 2., 2., 1.) : uProj * uView * vec4(p, 1.);
}
