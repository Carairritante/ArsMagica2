#version 120
// uMode: 0 keeps what is bright, 1 blurs along uStep, 2 shrinks, 3 pulls rays out of the light, 4 is the final picture,
// 5 is the focus of the lens, 6 the motion of the camera, 7 the horizontal flare of an anamorphic lens.
uniform sampler2D uTex0, uTex1, uTex2, uTex3, uTex4, uTex5; // screen, near glow, wide glow, rays, flare, depth
uniform int uMode, uSource;
uniform vec2 uStep, uSun, uFocus;
uniform vec2 uLight; // glow, rays
uniform vec2 uTone;  // palette, vignette
uniform vec3 uShadow, uBright;
uniform vec3 uBlow;  // ink frame (0 none, 1, 2 reversed), flash, smear
uniform vec3 uFlash;
uniform vec3 uShock; // combat micro-impact: ring radius, ring width, refraction strength
uniform vec3 uPulse; // combat micro-impact: chromatic split, rim flash, edge vignette
uniform float uAspect, uTime, uLens, uShutter;
uniform vec2 uDepth; // two terms of the projection, to turn depth into blocks
uniform vec2 uFocal; // blur at infinity in screen heights, distance in focus
uniform vec2 uTexel; // 1.0 / screen resolution (avoids dFdx/dFdy dependency in GLSL 120)
uniform mat4 uPast;  // from this frame's screen to the last one's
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

float blocks(vec2 at) {
    float z = texture2D(uTex5, at).r;
    return z > .999999 ? 1e6 : uDepth.y / (z * 2. - 1. + uDepth.x);
}

// Whoever is in focus stays sharp from the hand to the back.
float softness(float far) { return uFocal.x * clamp(abs(1. - uFocal.y / far) * 1.18 - .18, 0., 1.5); }

vec3 focus() {
    vec3 sum = texture2D(uTex0, vAt).rgb;
    float far = blocks(vAt), own = softness(far), total = 1., reach = uFocal.x * 1.5;
    float pixel = uTexel.y;
    for (int i = 0; i < 40; i++) {
        float r = reach * sqrt((float(i) + .5) / 40.), a = float(i) * 2.399963;
        vec2 at = vAt + vec2(cos(a) / uAspect, sin(a)) * r;
        float there = blocks(at), size = softness(there);
        // What is behind does not spill over what is in front of it and sharp.
        if (there > far) size = min(size, own * 2.);
        vec3 c = texture2D(uTex0, at).rgb;
        float m = smoothstep(r - pixel, r + pixel, size);
        sum += mix(sum / total, c, m);
        total += 1.;
    }
    return sum / total;
}

vec3 motion() {
    float z = texture2D(uTex5, vAt).r, far = blocks(vAt);
    vec4 was = uPast * vec4(vAt * 2. - 1., z * 2. - 1., 1.);
    vec3 own = texture2D(uTex0, vAt).rgb;
    if (was.w <= 0.) return own;
    vec2 way = (vAt - (was.xy / was.w * .5 + .5)) * uShutter;
    float size = length(way * vec2(uAspect, 1.));
    if (size < uTexel.y) return own;
    way *= min(1., .06 / size);
    float shift = hash(gl_FragCoord.xy) - .5, total = 1.;
    vec3 sum = own;
    for (int i = 0; i < 12; i++) {
        vec2 at = vAt + way * ((float(i) + .5 + shift) / 12. - .5);
        float w = step(far * .7, blocks(at));
        sum += texture2D(uTex0, at).rgb * w;
        total += w;
    }
    return sum / total;
}

vec3 streak() {
    vec3 sum = vec3(0.);
    float total = 0.;
    for (int i = -20; i <= 20; i++) {
        float w = exp(-abs(float(i)) * .13);
        vec3 c = texture2D(uTex1, vAt + uStep * float(i) * 3.5).rgb;
        sum += c * c * c * w;
        total += w;
    }
    return sum / total;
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
    vec2 px = uTexel * 2.;
    float l = luma(texture2D(uTex0, vAt).rgb);
    float edge = abs(luma(texture2D(uTex0, vAt + vec2(px.x, 0.)).rgb) - l) + abs(luma(texture2D(uTex0, vAt + vec2(0., px.y)).rgb) - l);
    float tone = smoothstep(.36, .44, l) * (1. - smoothstep(.10, .22, edge));
    float r = length(away), a = atan(away.y, away.x);
    float ray = hash(vec2(floor(a * 34.), uBlow.x)), wide = abs(fract(a * 34.) - .5) * 2.;
    tone = max(tone, step(.62, ray) * step(wide, smoothstep(.28 + .3 * ray, 1.1, r)));
    if (uBlow.x > 1.5) tone = 1. - tone;
    return mix(uShadow * .25, vec3(1.), tone);
}

// Micro-impacto de combate: onda de choque radial, aberração cromática direcional e pulso nas bordas.
vec3 combatImpact() {
    vec2 to = vAt - uFocus;
    vec2 scaled = to * vec2(uAspect, 1.);
    float dist = length(scaled);
    vec2 dir = dist > 1e-4 ? (to / dist) : vec2(0.);

    float ringDelta = dist - uShock.x;
    float band = exp(-(ringDelta * ringDelta) / max(1e-4, uShock.y * uShock.y));
    float envelope = smoothstep(0., .08, dist);
    float disp = band * uShock.z * envelope;

    vec2 sampleUv = clamp(vAt - dir * disp, vec2(.001), vec2(.999));
    float edgeDist = length((vAt - .5) * vec2(uAspect, 1.));
    float chroma = uPulse.x * (.35 * smoothstep(.18, .95, edgeDist) + 1.15 * band);
    vec2 cShift = dir * chroma;

    vec3 c;
    c.r = texture2D(uTex0, clamp(sampleUv + cShift, vec2(.001), vec2(.999))).r;
    c.g = texture2D(uTex0, sampleUv).g;
    c.b = texture2D(uTex0, clamp(sampleUv - cShift, vec2(.001), vec2(.999))).b;

    float rimGlow = band * uPulse.y * .65;
    float edgeFlash = smoothstep(.28, .98, edgeDist) * uPulse.y * .32;
    c = 1. - (1. - c) * (1. - clamp(uFlash * (rimGlow + edgeFlash), 0., .75));
    c *= 1. - uPulse.z * smoothstep(.38, 1.05, edgeDist * 1.18);
    c += (hash(gl_FragCoord.xy + uTime) - .5) / 255.;
    return clamp(c, 0., 1.);
}

void main() {
    vec3 c;
    if (uMode == 0) {
        vec2 px = uTexel;
        c = (bright(vAt + px) + bright(vAt - px) + bright(vAt + vec2(px.x, -px.y)) + bright(vAt + vec2(-px.x, px.y))) * .25;
    } else if (uMode == 1) {
        c = spread();
    } else if (uMode == 2) {
        c = (texture2D(uTex1, vAt + uStep).rgb + texture2D(uTex1, vAt - uStep).rgb
            + texture2D(uTex1, vAt + vec2(uStep.x, -uStep.y)).rgb + texture2D(uTex1, vAt + vec2(-uStep.x, uStep.y)).rgb) * .25;
    } else if (uMode == 3) {
        c = rays();
    } else if (uMode == 5) {
        c = focus();
    } else if (uMode == 6) {
        c = motion();
    } else if (uMode == 7) {
        c = streak();
    } else if (uMode == 8) {
        c = combatImpact();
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
        } else {
            c = texture2D(uTex0, vAt).rgb;
            if (uLens > 0.) {
                // The glass bends red and blue a little apart towards the corners.
                vec2 edge = (vAt - .5) * dot(vAt - .5, vAt - .5) * .010 * uLens;
                c.r = texture2D(uTex0, vAt - edge).r;
                c.b = texture2D(uTex0, vAt + edge).b;
            }
        }

        vec3 glow = vec3(0.);
        if (uLight.x > 0.) glow += (texture2D(uTex1, vAt).rgb * .55 + texture2D(uTex2, vAt).rgb * .9) * uLight.x;
        if (uLens > 0.) glow += texture2D(uTex4, vAt).rgb * vec3(.55, .75, 1.) * .9 * uLens;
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
