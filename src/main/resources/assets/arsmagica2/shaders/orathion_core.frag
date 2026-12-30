#version 120
uniform vec4 uLook;   // radius in blocks, time, strength, size of a block
uniform float uDeep;   // how far the plane of the cut is from the middle
varying vec2 vAt;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

void main() {
	float size = uLook.w, r = uLook.x;
	vec2 cell = floor(vAt / size), at = (cell + .5) * size, corner = abs(fract(vAt / size) - .5);
	float luck = hash(cell), d = length(vec3(at, uDeep)) + (luck - .5) * size * 2.2;
	if (length(vec3(at, uDeep)) > r - size * .3) discard;
	float grain = .82 + .30 * hash(floor(vAt / size * 4.)), edge = 1. - .28 * step(.46, max(corner.x, corner.y));
	float t = uLook.y * .06, deep = 1. - d / r;
	vec3 c;
	if (deep < .03) c = vec3(.45, .32, .20);
	else if (deep < .30) c = mix(vec3(.46), vec3(.30, .28, .30), smoothstep(.03, .30, deep)) + vec3(.75, .25, .04) * smoothstep(.90 - deep * .8, 1., luck);
	else if (deep < .52) c = vec3(.40, .11, .10) + vec3(1., .42, .06) * smoothstep(.72 - (deep - .30) * 2., 1., luck);
	else {
		float beat = .85 + .15 * sin(t * 3. + luck * 6.28);
		c = mix(vec3(1.2, .42, .06), vec3(1.5, 1.35, .85), smoothstep(.52, .95, deep)) * beat;
		edge = mix(edge, 1., .6);
	}
	// light of the core on everything around it
	c += vec3(1., .45, .12) * pow(max(deep, 0.), 1.6) * .6;
	gl_FragColor = vec4(c * grain * edge, uLook.z);
}
