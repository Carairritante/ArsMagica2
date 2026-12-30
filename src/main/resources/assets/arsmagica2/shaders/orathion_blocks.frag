#version 120
uniform sampler2D uAtlas;
uniform vec3 uEye, uLight;
uniform vec4 uLava;    // the corner of its picture and its size
uniform vec4 uTouch;   // where the shield is, and how strong its light
uniform vec4 uCuts[6]; // the World Slashes, and for each one its gap and the light of its line
uniform vec2 uGaps[6];
uniform float uBurst;
uniform float uCracks, uAlpha, uTime, uCloud, uHome;   // uHome: the player's own world, bright and alive
varying vec3 vPos, vNormal;
varying vec2 vUv, vCorner;
varying vec4 vColor;
varying float vCrack, vNew, vLamp, vWater, vEmber;

void main() {
	vec3 out3 = normalize(vPos), d = normalize(vPos - uEye);
	float sun = max(dot(normalize(vNormal * .45 + out3), uLight), 0.);
	if (uCloud > .5) {
		vec3 w = vec3(.95, .97, 1.) * vColor.a * (.80 + .30 * sun);
		gl_FragColor = vec4(w + vec3(.6, .8, 1.) * vNew, .78 * uAlpha * (1. - vNew));
		return;
	}
	vec4 t = texture2D(uAtlas, vUv);
	if (t.a < .3) discard;
	vec3 c = t.rgb * vColor.rgb, light = vec3(.60, .63, .72) + vec3(.62, .57, .46) * sun;
	if (vWater > .5) {
		c = mix(c, vec3(.10, .36, .74), .5) * (.93 + .07 * vNormal.x);
		c += vec3(.5, .6, .7) * pow(max(dot(normalize(vNormal + out3), normalize(uLight - d)), 0.), 40.) * .35;
	}
	// the shield just below paints the ground blue
	vec3 to = uTouch.xyz - vPos;
	float near = uTouch.w / (1. + dot(to, to) * .0016);
	light += vec3(.18, .48, .85) * near * (.55 + .45 * max(dot(vNormal, normalize(to)), 0.));
	// with the glare of the shield behind it, the ground above the player is in shadow
	light *= vColor.a * (1. - .52 * min(1., uTouch.w));
	// where it breaks, lava shows among burnt blocks and lights the ones beside it
	float open = max(0., uCracks - .18) * 1.25, hot = smoothstep(1. - open * .5, 1. - open * .5 + .04, vCrack) * step(.181, uCracks);
	float warm = smoothstep(.80 - open * .60, 1., vCrack) * min(1., open * 3.);
	c *= 1. - .55 * warm;
	light += vec3(1.3, .42, .08) * warm;
	c *= light;
	if (vLamp > .5) c = t.rgb * vec3(1.45, 1.2, .85);
	if (hot > .5) c = texture2D(uAtlas, uLava.xy + uLava.zw * vCorner).rgb * vec3(1.35, 1.15, 1.) * (1.05 + .15 * sin(uTime * .15 + vPos.x * .3 + vPos.z * .2));
	// air: thin over the ground below the eye, thick at the rim
	float rim = pow(1. - abs(dot(out3, d)), 3.);
	c = mix(c, c * vec3(1.12, 1.22, 1.16) + vec3(0., .015, .05), uHome);
	c = mix(c, vec3(.42, .68, 1.) * (.55 + .5 * sun + .25 * uHome), clamp(rim * .75, 0., .8) * (1. - .7 * hot));
	c += vec3(.55, .85, 1.) * vNew * 1.3;
	for (int i = 0; i < 6; i++) c += vec3(1.5, 1.2, 2.2) * uGaps[i].y * exp(-abs(dot(vPos, uCuts[i].xyz) - uCuts[i].w) * .30);
	// thrown out by the blast: white at first, then embers that go dark
	float hotter = exp(-uBurst / 55.);
	c = mix(c, c * .55 + vec3(1.5, .46 + .7 * hotter, .10 + 1.1 * hotter) * (.35 + .9 * vCrack), vEmber * (.35 + .65 * exp(-uBurst / 170.)));
	gl_FragColor = vec4(c, uAlpha);
}
