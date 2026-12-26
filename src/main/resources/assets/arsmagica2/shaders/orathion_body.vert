#version 120
attribute vec3 aPos;
attribute vec4 aNormal;
attribute vec4 aLook;   // occlusion, weight of the second bone, cloth
attribute vec4 aKind;   // material, first bone, second bone, part
uniform mat4 uBone[17];
uniform mat4 uView, uProj;
uniform float uTime, uSway, uSag, uFar;
varying vec3 vPos, vNormal, vRest;
varying float vShade, vMat, vPart, vCloth;

void main() {
	int a = int(aKind.y + .5), b = int(aKind.z + .5);
	mat4 m = uBone[a] * (1. - aLook.y) + uBone[b] * aLook.y;
	vec3 p = (m * vec4(aPos, 1.)).xyz;
	vec3 n = mat3(m[0].xyz, m[1].xyz, m[2].xyz) * aNormal.xyz;
	float c = aLook.z, t = uTime * .0549779;
	// cloth and hair in a slow wind that never stops
	vec3 wind = vec3(sin(p.y * .55 + t + p.z * .5) + .5 * sin(p.y * 1.3 - t * 1.7 + p.x), .25 * sin(p.x * .9 + t * 1.3), cos(p.y * .5 + t * .8 + p.x * .6));
	p += wind * c * c * uSway;
	p.y -= c * uSag;
	vPos = p; vNormal = normalize(n); vRest = aPos;
	vShade = aLook.x; vMat = aKind.x; vPart = a == 3 ? 3. : aKind.w; vCloth = c;
	vec4 eye = uView * vec4(p, 1.);
	gl_Position = uProj * eye;
	gl_ClipVertex = eye;   // the rift of the cinematic cuts the hand with a clip plane
	// Minecraft cuts what is far away: from a little before its limit on, depth is squeezed so that nothing is lost.
	float w = gl_Position.w, near = (1. + uProj[2][2] - uProj[3][2] / uFar) * uFar;
	if (uFar > 0. && w > uFar) gl_Position.z = w - near;
}
