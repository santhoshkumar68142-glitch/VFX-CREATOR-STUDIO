#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uMaskCenter;
uniform vec2 uMaskScale;
uniform float uMaskRotation;
uniform float uFeather;
uniform float uInvert;
uniform int uMaskShape;
varying vec2 vTexSamplingCoord;

void main() {
    vec4 source = texture2D(uTexSampler, vTexSamplingCoord);
    vec2 halfSize = max(uMaskScale * 0.5, vec2(0.001));
    vec2 delta = vTexSamplingCoord - uMaskCenter;
    float c = cos(uMaskRotation);
    float s = sin(uMaskRotation);
    vec2 rotatedDelta = vec2(
        delta.x * c + delta.y * s,
        -delta.x * s + delta.y * c
    );
    vec2 localDelta = abs(rotatedDelta);
    float signedDistance;

    if (uMaskShape == 1) {
        vec2 normalized = rotatedDelta / halfSize;
        signedDistance = (1.0 - length(normalized)) * min(halfSize.x, halfSize.y);
    } else if (uMaskShape == 2) {
        signedDistance = halfSize.x - localDelta.x;
    } else {
        signedDistance = min(halfSize.x - localDelta.x, halfSize.y - localDelta.y);
    }

    float alpha = uFeather <= 0.0001
        ? step(0.0, signedDistance)
        : smoothstep(-uFeather, uFeather, signedDistance);
    if (uInvert > 0.5) alpha = 1.0 - alpha;
    source.a *= alpha;
    gl_FragColor = source;
}
