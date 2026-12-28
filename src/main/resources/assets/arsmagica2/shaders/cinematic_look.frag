#version 120
// uMode: 0 keeps what is bright, 1 blurs along uStep, 2 shrinks, 3 pulls rays out of the light, 4 is the final picture.
uniform sampler2D uTex0, uTex1, uTex2, uTex3; // screen, near glow, wide glow, rays
uniform int uMode, uSource;
uniform vec2 uStep, uSun, uFocus;
uniform vec2 uLight; // glow, rays
uniform vec2 uTone;  // palette, vignette
uniform vec3 uShadow, uBright;
uniform vec3 uBlow;  // ink frame (0 none, 1, 2 reversed), flash, smear
uniform vec3 uFlash;
uniform float uAspect, uTime;
varying vec2 vAt;

float luma(vec3 c) { return dot(c, vec3(.299, .587, .114)); }
float hash(vec2 p) { return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453); }

vec3 bright(vec2 at) {
    vec3 c = texture2D(uTex0, at).rgb;
    float top = max(c.r, max(c.g, c.b));
    return c * smoothstep(.62, 1., top);
}

vec3 source(vec2 at) { return uSource == 2 ? texture2D(uTex2, at).rgb : texture2D(uTex1, at).rgb; }

vec3 spread() {
    vec3 c = source(vAt) * .227;
    c += (source(vAt + uStep * 1.385) + source(vAt - uStep * 1.385)) * .316;
    return c + (source(vAt + uStep * 3.231) + source(vAt - uStep * 3.231)) * .0705;
}

vec3 rays() {
    vec2 step = (uSun - vAt) / 28.;
    vec2 at = vAt + step * hash(gl_FragCoord.xy);
    vec3 sum = vec3(0.);
    float weight = 1.;
    for (int i = 0; i < 28; i++) {
        if (at.x > 0. && at.x < 1. && at.y > 0. && at.y < 1.) sum += texture2D(uTex1, at).rgb * weight;
        weight *= .945;
        at += step;
    }
    return sum / 14.;
}

// Two inks and the lines of the blow, drawn from the light and dark of the frame itself.
vec3 ink(vec3 c, vec2 away) {
    vec2 px = vec2(dFdx(vAt.x), dFdy(vAt.y)) * 2.;
    float l = luma(texture2D(uTex0, vAt).rgb);
    float edge = abs(luma(texture2D(uTex0, vAt + vec2(px.x, 0.)).rgb) - l) + abs(luma(texture2D(uTex0, vAt + vec2(0., px.y)).rgb) - l);
    float tone = smoothstep(.36, .44, l) * (1. - smoothstep(.10, .22, edge));
    float r = length(away), a = atan(away.y, away.x);
    float ray = hash(vec2(floor(a * 34.), uBlow.x)), wide = abs(fract(a * 34.) - .5) * 2.;
    tone = max(tone, step(.62, ray) * step(wide, smoothstep(.28 + .3 * ray, 1.1, r)));
    if (uBlow.x > 1.5) tone = 1. - tone;
    return mix(uShadow * .25, vec3(1.), tone);
}

void main() {
    vec3 c;
    if (uMode == 0) {
        vec2 px = vec2(dFdx(vAt.x), dFdy(vAt.y)) * .25;
        c = (bright(vAt + px) + bright(vAt - px) + bright(vAt + vec2(px.x, -px.y)) + bright(vAt + vec2(-px.x, px.y))) * .25;
    } else if (uMode == 1) {
        c = spread();
    } else if (uMode == 2) {
        c = (texture2D(uTex1, vAt + uStep).rgb + texture2D(uTex1, vAt - uStep).rgb
            + texture2D(uTex1, vAt + vec2(uStep.x, -uStep.y)).rgb + texture2D(uTex1, vAt + vec2(-uStep.x, uStep.y)).rgb) * .25;
    } else if (uMode == 3) {
        c = rays();
    } else {
        vec2 away = (vAt - uFocus) * vec2(uAspect, 1.);
        if (uBlow.z > .004) {
            // The blow throws the picture away from its centre and splits the colours for an instant.
            vec2 pull = (vAt - uFocus) * .10 * uBlow.z;
            c = vec3(0.);
            for (int i = 0; i < 8; i++) {
                vec2 at = vAt - pull * (float(i) + hash(gl_FragCoord.xy)) / 8.;
                c += vec3(texture2D(uTex0, at - pull * .12).r, texture2D(uTex0, at).g, texture2D(uTex0, at + pull * .12).b);
            }
            c /= 8.;
        } else c = texture2D(uTex0, vAt).rgb;

        vec3 glow = vec3(0.);
        if (uLight.x > 0.) glow += (texture2D(uTex1, vAt).rgb * .55 + texture2D(uTex2, vAt).rgb * .9) * uLight.x;
        if (uLight.y > 0.) glow += texture2D(uTex3, vAt).rgb * uLight.y;
        c = 1. - (1. - c) * (1. - clamp(glow, 0., .96));

        float l = luma(c);
        vec3 tint = mix(uShadow, uBright, smoothstep(.02, .75, l));
        vec3 toned = c * mix(vec3(1.), tint / max(luma(tint), .08), .45);
        toned = mix(toned, toned * toned * (3. - 2. * toned), .55) + uShadow * .05 * (1. - l);
        c = mix(c, toned, uTone.x);
        c *= 1. - uTone.y * smoothstep(.35, 1.05, length((vAt - .5) * vec2(1.25, 1.1)) * 1.25);

        if (uBlow.x > .5) c = ink(c, away);
        else {
            // Overexposure: what was bright burns out first, and the dark stays dark instead of turning grey.
            float f = clamp(uBlow.y * (1. - .3 * length(away)), 0., 1.);
            c = 1. - (1. - clamp(c * (1. + 2.5 * f), 0., 1.)) * (1. - uFlash * f * f);
        }
        c += (hash(gl_FragCoord.xy + uTime) - .5) / 255.;
    }
    gl_FragColor = vec4(c, 1.);
}
