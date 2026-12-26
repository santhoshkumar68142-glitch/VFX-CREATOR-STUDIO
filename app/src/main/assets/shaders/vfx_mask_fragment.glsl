#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform vec2 uMaskCenter;
uniform vec2 uMaskScale;
uniform float uFeather;
uniform float uInvert;
uniform int uMaskShape;
varying vec2 vTexSamplingCoord;

void main() {
    vec4 source = texture2D(uTexSampler, vTexSamplingCoord);
    vec2 p = (vTexSamplingCoord - uMaskCenter) / max(uMaskScale, vec2(0.001));
    float edgeDistance;
    if (uMaskShape == 1) {
        edgeDistance = length(p);
    } else if (uMaskShape == 2) {
        edgeDistance = abs(p.x);
    } else {
        edgeDistance = max(abs(p.x), abs(p.y));
    }
    float feather = max(uFeather, 0.001);
    float alpha = 1.0 - smoothstep(1.0 - feather, 1.0 + feather, edgeDistance);
    if (uInvert > 0.5) alpha = 1.0 - alpha;
    source.a *= alpha;
    gl_FragColor = source;
}
