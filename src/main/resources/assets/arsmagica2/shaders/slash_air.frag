#version 110
// The air round a World Slash: it bends along the cut, darkens and loses its colour, most of all beside the line.
uniform sampler2D uPicture;
uniform vec2 uLine[9];  // the cut on the screen, from the bottom left, 0..1
uniform vec4 uAir;      // darkness, lost colour, bend, width of the screen over its height
uniform float uSeen;    // 1 when the cut is in view
varying vec2 vAt;

void main() {
    vec2 wide = vec2(uAir.w, 1.0), p = vAt * wide, away = vec2(0.0);
    float best = 9.0;
    for (int i = 0; i < 8; i++) {
        vec2 a = uLine[i] * wide, ab = uLine[i + 1] * wide - a;
        vec2 gap = p - a - ab * clamp(dot(p - a, ab) / max(dot(ab, ab), 0.000001), 0.0, 1.0);
        float d = length(gap);
        if (d < best) { best = d; away = gap / max(d, 0.0001); }
    }
    float beside = uSeen * exp(-best * best / 0.09);
    vec2 bend = -away * uAir.z * uSeen * exp(-best * best / 0.006) * smoothstep(0.0, 0.012, best) / wide;
    vec3 c = vec3(texture2D(uPicture, vAt + bend * 1.35).r, texture2D(uPicture, vAt + bend).g, texture2D(uPicture, vAt + bend * 0.7).b);
    float grey = dot(c, vec3(0.30, 0.59, 0.11));
    c = mix(c, vec3(grey), uAir.y * mix(0.6, 1.0, beside));
    gl_FragColor = vec4(c * (1.0 - uAir.x * mix(0.62, 1.0, beside)), 1.0);
}
