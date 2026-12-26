#version 120
uniform vec4 uAt, uShape, uLook;   // look: strength, heat where it is pressed, damage, golden (the second screen, of a friend)
varying vec3 vPos;
varying vec2 vWay;
varying float vArc, vPress;

float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }

void main() {
	float t = uShape.w, far = vArc * uAt.w * .72;
	vec2 p = normalize(vWay) * far / 8.5;
	// hexagons: the nearest of two grids of centres
	const vec2 r = vec2(1., 1.7320508);
	vec2 a = mod(p, r) - r * .5, b = mod(p - r * .5, r) - r * .5, g = dot(a, a) < dot(b, b) ? a : b, id = p - g;
	vec2 q = abs(g);
	float edge = .5 - max(q.x, dot(q, r * .5)), px = clamp(length(fwidth(p)), .001, .5), luck = hash(floor(id * 4. + .5));
	float line = smoothstep(.028 + px, .012, edge) * mix(1., .30, smoothstep(.05, .35, px));
	float halo = pow(1. - clamp(edge * 2., 0., 1.), 5.);
	// it closes from the top down, with a bright front
	float front = uShape.z * 3.5 - vArc - .10 * luck;
	if (front < 0.) discard;
	float born = exp(-front * 9.) * step(uShape.z, .995);
	// plates that break and leave holes
	float hurt = uLook.z, gone = smoothstep(0., .12, hurt - .45 - .5 * luck);
	vec3 n = normalize(cross(dFdx(vPos), dFdy(vPos)));
	float rim = pow(1. - abs(dot(n, normalize(vPos))), 2.5);
	float wave = pow(.5 + .5 * sin(far * .16 - t * .42), 10.), pulse = .75 + .25 * sin(t * .23 + luck * 6.28);
	float touch = uLook.y * vPress * exp(-far * far / 5200.), seam = uLook.y * (1. - abs(vPress * 2. - 1.)) * step(.001, vPress);
	vec3 blue = mix(vec3(.12, .55, 1.), vec3(1., .42, .16), clamp(hurt * .9 - .2 + .3 * luck * hurt, 0., 1.));
	vec3 pale = mix(vec3(.62, .92, 1.), vec3(1., .85, .6), clamp(hurt - .2, 0., 1.));
	blue = mix(blue, vec3(1., .58, .10), uLook.w); pale = mix(pale, vec3(1., .90, .62), uLook.w);
	vec3 c = pale * line * (.62 * pulse + .8 * wave + .9 * touch + .5 * rim);
	c += blue * halo * (.16 + .22 * wave + .35 * touch);
	c += blue * (.05 + .10 * wave + .55 * rim * (1. - .6 * vPress) + .16 * touch * pulse);
	c += vec3(.8, .95, 1.) * (seam * .55 + born * 1.6);
	float k = uLook.x * (1. - gone), body = clamp(.05 + .20 * line + .16 * rim, 0., .5);
	gl_FragColor = vec4(c * k, body * k);
}
