#version 120
uniform vec4 uAt, uShape, uLook;   // look: strength, heat where it is pressed, damage, golden (the second screen, of a friend)
uniform vec4 uMend;                // where a friend mends the screen: point, how far it went, strength
varying vec3 vPos;
varying vec2 vPlane;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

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
	// plates that break and leave holes
	float away = length(vPlane - uMend.xy) - uMend.z;
	float hurt = uLook.z * (1. - uMend.w * (1. - smoothstep(-16., 2., away))), gone = smoothstep(0., .12, hurt - .45 - .5 * luck);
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
	c += vec3(.72, .60, 1.) * uMend.w * exp(-abs(away) * .13) * (.55 + 1.6 * line + .8 * halo);
	float k = uLook.x * (1. - gone), body = clamp(.05 + .20 * line + .16 * rim, 0., .5);
	gl_FragColor = vec4(c * k, body * k);
}
