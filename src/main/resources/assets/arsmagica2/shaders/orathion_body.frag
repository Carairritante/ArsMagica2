#version 120
uniform sampler3D uNoise;    // r: soft clouds, g: finer clouds, b: another field
uniform vec3 uEye;           // camera, in the body's space
uniform vec4 uClipPlane;     // optional eye-space clip plane (0,0,0,1 when disabled)
uniform float uTime, uDrain, uDeath, uAlpha, uBare, uMist, uDepthOnly, uSpirit, uLeft;   // uLeft: how much of an arm is left, from the shoulder
varying vec3 vPos, vNormal, vRest;
varying float vShade, vMat, vPart, vCloth;
varying vec4 vEye;

float fbm(vec3 p) { return texture3D(uNoise, p * .11).r; }
float fine(vec3 p) { return texture3D(uNoise, p * .11).g; }
// How far a point is from where the clouds are .5, by their slope: even lines, without blots.
float line(vec3 p) {
	float f = fbm(p), e = .35;
	return abs(f - .5) / max(length(vec3(fbm(p + vec3(e, 0., 0.)), fbm(p + vec3(0., e, 0.)), fbm(p + vec3(0., 0., e))) - f) / e, .10);
}
float hash(vec3 p) { p = fract(p * .3183099 + .1); p *= 17.; return fract(p.x * p.y * p.z * (p.x + p.y + p.z)); }

vec3 stars(vec3 d, float s, float r) {
	vec3 p = d * s, i = floor(p), o = fract(p) - .5 - .5 * (vec3(hash(i), hash(i + 7.), hash(i + 13.)) - .5);
	float k = hash(i + 29.);
	return mix(vec3(.7, .85, 1.), vec3(1., .85, .7), hash(i + 3.)) * smoothstep(r, 0., length(o)) * step(.55, k) * (.55 + .45 * sin(uTime * .0500037 + k * 40.));
}

// A window to space: it hardly moves with him, so his mantle looks open to somewhere far away.
vec3 cosmos(vec3 d, float bright) {
	vec3 q = d * 11. + vPos * .16 + vec3(0., -uTime * .0011995, 0.);
	float n = fbm(q), m = fbm(q * 2.1 + 4.), f = fine(q * 3.3 + 9.);
	vec3 c = mix(vec3(.018, .01, .07), vec3(.24, .045, .56), smoothstep(.40, .74, n));
	c += vec3(.04, .40, .85) * smoothstep(.54, .80, m) * .6;
	c += vec3(1., .30, .62) * pow(smoothstep(.27, .50, n * m), 2.) * 1.1;
	c *= .35 + 1.0 * f;
	c += stars(d + vPos * .004, 34., .13) * 1.8 + stars(d.zxy + vPos * .008, 78., .16) * .9;
	return c * bright * (1. - .94 * uDrain);
}

void main() {
	if (dot(vEye, uClipPlane) < 0.) discard;
	vec3 r = vRest, d = normalize(vPos - uEye), n = normalize(vNormal);
	bool inside = dot(n, d) > 0.;
	if (inside) n = -n;
	float mat = floor(vMat + .5), a = vShade, alpha = uAlpha;
	if (uBare > 0. && uMist > .5 && vPart > 2.5 && fine(r * 9.) < uBare * 1.1) discard;   // the helmet falls to dust
	if (uMist > .5) alpha *= smoothstep(-2.0, 1.9, vPos.y + 2.2 * (fbm(vec3(vPos.x * 2., vPos.z * 2., uTime * .0099747)) - .5));
	vec3 crack = vec3(0.);
	if (uDeath > 0.) {
		float field = fbm(r * 1.15) * .72 + fine(r * 2.2) * .28, vein = min(line(r * 1.05 + 5.), line(r * 2.6 + 9.) * 1.7), g = smoothstep(.0, .55, uDeath);
		crack = vec3(2.1, 1.0, .30) * smoothstep(.012 + .045 * g, .0, vein) * g * 1.6;
		float gone = (uDeath - .35) / .65 * 1.35 - (r.y + (uMist > .5 ? 0. : 6.)) * .012;
		float k = field - gone * .85 + .02;
		if (uDeath >= 1. || (uDeath > .35 && k < 0.)) discard;
		crack += vec3(2.6, 1.4, .5) * smoothstep(.045, .0, k) * smoothstep(.3, .45, uDeath);
	}
	if (uMist < .5 && uLeft < 50.) {
		float k = uLeft + 1.6 * (fine(r * 2.2) - .5) - r.y;
		if (k < 0.) discard;
		crack += vec3(3., 1.5, .5) * smoothstep(.55, .0, k) + (inside ? vec3(2.2, .8, .2) : vec3(0.));
	}
	if (alpha < .004) discard;
	if (uDepthOnly > .5) { gl_FragColor = vec4(0.); return; }

	float fres = pow(1. - max(dot(n, -d), 0.), 3.);
	vec3 L = normalize(vec3(.55, .75, .75)), L2 = normalize(vec3(-.8, .25, -.55)), L3 = normalize(vec3(.9, .1, -.5));
	vec3 alb, em = vec3(0.);
	float sp = 0., gl = 20.;
	bool gold = false;
	if (mat == 1.) {
		if (inside) { alb = vec3(0.); em = cosmos(d, .9); fres = 0.; }
		else {
			alb = mix(vec3(.018, .009, .062), vec3(.062, .018, .150), fbm(r * 2.3));
			alb *= .85 + .5 * fine(vec3(r.x, r.y * .15, r.z) * 7.);                       // the weave of the cloth
			float hem = uMist > .5 ? smoothstep(4.6, -1., r.y) : 0.;
			em = cosmos(d, .13 + .55 * hem);
			sp = .16; gl = 9.;
		}
	} else if (mat == 2.) {
		gold = true;
		alb = vec3(.62, .29, .055) * (.70 + .50 * fine(r * 6.));
		float etch = abs(fine(r * 3.1 + 2.) - .5);
		alb *= .80 + .20 * smoothstep(.0, .014, etch);
		sp = .95; gl = 46.; em = vec3(.035, .014, .002);
		if (vPart > 1.5 && vPart < 2.5) em += vec3(1.0, .40, .06) * .34 * (1. - .85 * uDrain);
		if (vPart > .5 && vPart < 1.5) { em += vec3(1.5, .80, .22) * (1. - .9 * uDrain) * (.75 + .25 * sin(uTime * .0599957 + r.x * 3.)); }
	} else if (mat == 3.) {
		alb = vec3(.085, .055, .19); sp = .75; gl = 40.;
		float v = abs(fbm(r * 5.2) - .5);
		em = vec3(1., .66, .28) * smoothstep(.016, .0, v) * .75 * (1. - .8 * uDrain) + cosmos(d, .30);
	} else if (mat == 4.) { em = vec3(.55, 1.9, 2.9) * (1. - .75 * uDrain); alb = vec3(0.); }
	else if (mat == 5.) { em = cosmos(d, 1.15 - .4 * fres); alb = vec3(0.); fres = 0.; }   // a hole into space: no light falls on it
	else if (mat == 6.) {
		alb = vec3(.185, .070, .42) * (.80 + .36 * fbm(r * 6.)); sp = .30; gl = 26.;
		em = cosmos(d, .10) + alb * .08;
	} else if (mat == 7.) {
		alb = mix(vec3(.045, .018, .12), vec3(.17, .065, .40), fine(vec3(r.x * 9., r.y * 1.1, r.z * 9.))); sp = .5; gl = 18.;
		em = cosmos(d, .10 + .25 * vCloth);
	} else if (mat == 8.) { float e = dot(n, -d); em = mix(vec3(1.6, .55, .08), vec3(2.6, 1.9, 1.0), e * e) * (1. - .85 * uDrain) * (.92 + .08 * sin(uTime * .0799797)); alb = vec3(0.); }
	else if (mat == 9.) { em = mix(vec3(.10, .32, 1.1), vec3(.55, 1.1, 2.0), pow(max(dot(n, -d), 0.), 5.)) * (1. - .85 * uDrain); alb = vec3(.2); sp = 1.; }
	else if (mat == 10.) { em = vec3(.25, 1.35, 2.2) * (.75 + .35 * sin(r.y * 9. + uTime * .1199915)) * (1. - .9 * uDrain); alb = vec3(0.); }
	else {
		alb = mix(vec3(.028, .010, .095), vec3(.095, .028, .225), fbm(r * 3.4)); sp = .45; gl = 38.;
		em = cosmos(d, .22);
	}

	float dif = max(dot(n, L), 0.) * mix(1., a, .6);
	vec3 h = normalize(L - d);
	vec3 c = alb * (dif * vec3(1.35, 1.12, .98) + a * mix(vec3(.30, .16, .45), vec3(.42, .5, .95), n.y * .5 + .5) * .48);
	vec3 orb = vec3(-3., 9.8, 6.) - vPos;                                        // light of the magic he holds
	c += alb * max(dot(n, normalize(orb)), 0.) * vec3(1.6, 1., .4) * 1.4 / (1. + dot(orb, orb)) * (1. - uDrain);
	c += sp * pow(max(dot(n, h), 0.), gl) * a * (gold ? vec3(1.6, 1.1, .6) : mat == 1. || mat == 11. || mat == 7. ? vec3(.62, .34, 1.) : vec3(.95, .80, 1.));
	if (gold) {
		vec3 q = reflect(d, n);
		float sky = .05 + .85 * smoothstep(.1, .8, q.y) + .30 * smoothstep(-.3, -.8, q.y) + .30 * smoothstep(.35, .9, q.x) * smoothstep(-.4, .2, q.y);
		c += alb * sky * mix(vec3(1.), vec3(.85, .7, 1.25), smoothstep(.1, -.6, q.y)) * a * 1.05;
	}
	c += fres * a * (max(dot(n, L2), 0.) * vec3(.3, .75, 1.6) * 1.2 + max(dot(n, L3), 0.) * vec3(1.6, .35, 1.1) + vec3(.07, .035, .16)) * (1. - .5 * uDrain);
	c += em * mix(1., a, .35) + crack;
	c *= .86;
	c = c * (2.51 * c + .03) / (c * (2.43 * c + .59) + .14);
	if (uSpirit > .5) {   // a hand of mana: the same skin, seen as light, thin in the middle and bright at the edge
		float rim = pow(1. - abs(dot(n, d)), 1.6), flow = smoothstep(.055, .0, abs(fbm(r * 2.6 + vec3(0., -uTime * .02, 0.)) - .5));
		c = c * .40 + mix(vec3(.16, .05, .55), vec3(.34, .55, 1.0), rim) * (.16 + 1.0 * rim) + vec3(.55, .35, .80) * flow * .30;
		float gold = uSpirit - 1.;   // the arms he gave up burn inside it
		c = mix(c, vec3(1.0, .50, .14) * (.25 + 1.0 * rim) + vec3(1.0, .78, .40) * flow * .7, .85 * gold);
		alpha *= clamp((.40 + .30 * gold) + .60 * rim + .3 * flow, 0., .95) * smoothstep(5.2, 6.6, r.y);
	}
	gl_FragColor = vec4(pow(clamp(c, 0., 1.), vec3(.4545)), alpha);
}
