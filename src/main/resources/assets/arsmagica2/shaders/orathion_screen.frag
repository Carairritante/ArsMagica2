#version 120
uniform vec4 uAt, uShape, uLook;   // look: strength, heat where it is pressed, damage, golden (the second screen, of a friend)
uniform vec4 uHold;                // where a friend steadies the screen: point, how far it went, strength
uniform vec4 uWorn;                // where the holder stands, share of the plates already lost
varying vec3 vPos;
varying vec2 vPlane;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

// Order in which each plate falls. Whole numbers, so WardStress.level gives the same answer.
float level(vec2 id) {
	float n = floor(id.x * 2. + .5), m = floor(id.y / .8660254 + .5);
	float luck = mod(n * n * 7. + m * m * 13. + n * m * 5. + n * 31. + m * 17., 101.) / 101.;
	float patch_ = .5 + .5 * sin(n * .43 + 1.7 * sin(m * .31)) * cos(m * .37 + .9 * sin(n * .23));
	vec2 d = id * 8.5 - uWorn.xy;
	return .02 + .97 * smoothstep(.12, .88, .55 * luck + .45 * patch_) + exp(-dot(d, d) / 60.);
}

void main() {
	float t = uShape.w, dist = length(vPlane);
	vec2 p = vPlane / 8.5;
	// hexagons: the nearest of two grids of centres
	const vec2 r = vec2(1., 1.7320508);
	vec2 a = mod(p, r) - r * .5, b = mod(p - r * .5, r) - r * .5, g = dot(a, a) < dot(b, b) ? a : b, id = p - g;
	vec2 q = abs(g);
	float edge = .5 - max(q.x, dot(q, r * .5)), px = clamp(length(fwidth(p)), .001, .5), luck = hash(floor(id * 4. + .5));
	float line = (1. - smoothstep(.012, .028 + px, edge)) * mix(1., .30, smoothstep(.05, .35, px));
	float halo = pow(1. - clamp(edge * 2., 0., 1.), 5.);
	// Keep the outer edge legible even in a nearly side-on shot.
	float front = max(0., uAt.w * uShape.y * uShape.z - dist);
	float born = exp(-front * .24) * mix(1., .45, smoothstep(.92, 1., uShape.z));
	// plates that fell leave holes for good; the next ones to go burn first
	float away = length(vPlane - uHold.xy) - uHold.z;
	float hurt = uLook.z * (1. - .6 * uHold.w * (1. - smoothstep(-16., 2., away)));
	float left = uWorn.z > 0. ? level(id) - uWorn.z : 1., gone = 1. - step(0., left), loose = (1. - smoothstep(0., .10, left)) * (.35 + .65 * hurt);
	vec3 n = normalize(cross(dFdx(vPos), dFdy(vPos)));
	float rim = pow(max(0., 1. - abs(dot(n, normalize(vPos)))), 2.5);
	float wave = pow(.5 + .5 * sin(dist * .16 - t * .42), 10.), pulse = .75 + .25 * sin(t * .23 + luck * 6.28);
	float load = smoothstep(0., 12., uShape.x);
	float touch = uLook.y * load * exp(-dist * dist / 5200.);
	float seam = load * exp(-abs(dist - sqrt(300. * uShape.x)) * .17);
	vec3 blue = mix(vec3(.12, .55, 1.), vec3(1., .42, .16), clamp(hurt * .9 - .2 + .3 * luck * hurt, 0., 1.));
	vec3 pale = mix(vec3(.62, .92, 1.), vec3(1., .85, .6), clamp(hurt - .2, 0., 1.));
	blue = mix(blue, vec3(1., .58, .10), uLook.w); pale = mix(pale, vec3(1., .90, .62), uLook.w);
	vec3 c = pale * line * (.62 * pulse + .8 * wave + .9 * touch + .5 * rim);
	c += blue * halo * (.16 + .22 * wave + .35 * touch);
	c += blue * (.05 + .10 * wave + .24 * rim * (1. - .6 * touch) + .16 * touch * pulse);
	c += vec3(.8, .95, 1.) * (seam * .38 + born * 1.25);
	c += vec3(1., .46, .14) * loose * (.10 + 1.1 * line + .6 * halo) * (.7 + .3 * sin(t * 1.3 + luck * 6.28));
	c += vec3(.72, .60, 1.) * uHold.w * exp(-abs(away) * .13) * (.55 + 1.6 * line + .8 * halo);
	float k = uLook.x * (1. - gone), body = clamp(.05 + .20 * line + .16 * rim, 0., .5);
	gl_FragColor = vec4(c * k, body * k);
}
