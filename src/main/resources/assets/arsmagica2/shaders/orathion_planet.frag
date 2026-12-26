#version 120
uniform sampler3D uNoise;
uniform vec3 uEye, uLight;
uniform float uTime, uKind, uCracks, uAlpha, uMode;   // mode 0 planet, 1 glow, 2 lightning, 3 rings, 4 air of a planet
uniform vec4 uGone;   // the ground around this point has turned into blocks, up to this angle
varying vec3 vPos;
varying vec2 vUv;

float fbm(vec3 p) { return texture3D(uNoise, p * .11).r * .62 + texture3D(uNoise, p * .37 + .3).r * .25 + texture3D(uNoise, p * 1.21 + .7).r * .13; }

// How far a point is from where the clouds are .5, by their slope: even lines, without blots.
float line(vec3 p) {
	float f = fbm(p), e = .12;
	return abs(f - .5) / max(length(vec3(fbm(p + vec3(e, 0., 0.)), fbm(p + vec3(0., e, 0.)), fbm(p + vec3(0., 0., e))) - f) / e, .22);
}

vec3 air() { return uKind < .5 || uKind > 5.5 ? vec3(.3, .6, 1.) : uKind < 1.5 ? vec3(1., .35, .1) : uKind > 3.5 && uKind < 4.5 ? vec3(.8, .35, 1.) : vec3(.6); }

void main() {
	if (uMode > .5) {
		vec4 c = gl_Color; float r = length(vUv), k;
		if (uMode < 1.5) k = pow(max(0., 1. - r), 2.2);
		else if (uMode < 2.5) k = pow(max(0., 1. - abs(vUv.y)), 1.6);
		else if (uMode < 3.5) { float b = .5 + .5 * sin(r * 46.) * sin(r * 19. + 2.); k = smoothstep(1.30, 1.36, r) * smoothstep(2.15, 2.05, r) * (.35 + .65 * b) * (1. - .8 * smoothstep(.02, .0, abs(r - 1.80))); }
		else k = r < .80 ? 0. : pow(max(0., 1. - (r - .80) / .20), 3.);
		if (uMode > 1.5 && uMode < 2.5) c.rgb = mix(c.rgb, vec3(1.), smoothstep(.55, 1., k));
		if (k * c.a < .003) discard;
		gl_FragColor = vec4(c.rgb, c.a * k);
		return;
	}
	float edge = 0.;
	if (uGone.w >= 0.) {
		vec3 c = floor(normalize(vPos) * 60.);
		edge = acos(clamp(dot(normalize(vPos), uGone.xyz), -1., 1.)) + .22 * fract(sin(dot(c, vec3(12.9898, 78.233, 37.719))) * 43758.5453) - uGone.w;
		if (edge < 0.) discard;
		edge = smoothstep(.16, 0., edge);
	}
	vec3 n = normalize(vPos), d = normalize(vPos - uEye), q = n;
	float s = sin(uTime * .00109083), o = cos(uTime * .00109083);
	q.xz = mat2(o, s, -s, o) * q.xz;
	q += vec3(13.7, 21.3, 9.1) + uKind * 3.7;
	float h = fbm(q * 2.6 + 3.), e = .012;
	vec3 g = (vec3(fbm((q + vec3(e, 0., 0.)) * 2.6 + 3.), fbm((q + vec3(0., e, 0.)) * 2.6 + 3.), fbm((q + vec3(0., 0., e)) * 2.6 + 3.)) - h) / e;
	g.xz = mat2(o, -s, s, o) * g.xz;
	float land = 1.;
	vec3 c;
	if (uKind < .5) {
		land = smoothstep(.505, .52, h);
		c = mix(mix(vec3(.01, .07, .22), vec3(.03, .28, .45), smoothstep(.40, .51, h)), mix(vec3(.10, .27, .08), mix(vec3(.42, .33, .18), vec3(.9), smoothstep(.62, .69, h)), smoothstep(.54, .62, h)), land);
		c = mix(c, vec3(.92), smoothstep(.80, .88, max(n.y, -.76 * n.y) + .1 * h));   // little ice in the south: that is the side the player holds
	} else if (uKind < 1.5) c = mix(vec3(.05, .03, .035), vec3(.24, .10, .06), smoothstep(.3, .7, h));
	else if (uKind < 2.5) c = mix(vec3(.35, .62, .85), vec3(.93, .97, 1.), smoothstep(.38, .6, h));
	else if (uKind < 3.5 || uKind > 5.5) {
		float b = q.y * 9. + h * 4.2, t = .5 + .3 * sin(b) + .2 * sin(b * 2.7 + 1.);
		c = uKind < 3.5 ? mix(vec3(.55, .25, .10), vec3(.98, .80, .55), t) : mix(vec3(.04, .25, .38), vec3(.45, .92, .85), t);
		land = .06;
	} else if (uKind < 4.5) c = mix(vec3(.20, .045, .40), vec3(.95, .45, .95), smoothstep(.40, .68, h));
	else c = mix(vec3(.15), vec3(.56, .54, .50), smoothstep(.32, .68, h));
	vec3 bn = normalize(n - land * (g - n * dot(g, n)) * .16);
	float dif = max(dot(bn, uLight), 0.), f = pow(1. - max(dot(n, -d), 0.), 3.), cl = 0.;
	if (uKind < .5) { cl = smoothstep(.50, .66, fbm(q * 3.4 + vec3(9., 1. + uTime * .0006, 4.) + h * 1.6)); c = mix(c, vec3(.9), cl * .75); }
	// the side in the dark keeps its colours: a little blue from space, and the mana that holds it when it cracks
	c = c * (dif * 1.55 + mix(vec3(.050, .055, .075), vec3(.17, .15, .24), min(1., uCracks * 1.5)));
	if (uKind < .5) c += (1. - land) * (1. - cl) * pow(max(dot(n, normalize(uLight - d)), 0.), 90.) * .4;
	if (uKind > .5 && uKind < 1.5) c += vec3(2.6, .75, .12) * smoothstep(.022, .0, abs(fbm(q * 4.4 + 9.) - .5));
	c += air() * f * (dif * 1.3 + .12);
	if (uCracks > 0.) {   // the hold on it breaks its skin
		float v = min(line(q * 3.7 + 20.) / 3.7, line(q * 8.3 + 31.) / 8.3 * 2.2), w = .0025 + .011 * uCracks;
		c *= 1. - .45 * uCracks * smoothstep(w * 3., w, v);
		c += vec3(2.4, 1.0, .28) * smoothstep(w, 0., v) * (.35 + 1.4 * uCracks) + vec3(.9, .25, .05) * smoothstep(w * 5., 0., v) * uCracks * .5;
	}
	c += vec3(.5, .9, 1.3) * edge;
	c = c * (2.51 * c + .03) / (c * (2.43 * c + .59) + .14);
	gl_FragColor = vec4(pow(clamp(c, 0., 1.), vec3(.4545)), uAlpha);
}
