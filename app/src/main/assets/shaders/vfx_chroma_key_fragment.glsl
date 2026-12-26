#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform vec3 uKeyColor;
uniform float uThreshold;
uniform float uSoftness;
uniform float uSpill;
varying vec2 vTexSamplingCoord;

void main() {
    vec4 source = texture2D(uTexSampler, vTexSamplingCoord);
    float distanceToKey = distance(source.rgb, uKeyColor) / 1.7320508;
    float edge = max(uSoftness, 0.001);
    float keepAlpha = smoothstep(uThreshold, min(1.0, uThreshold + edge), distanceToKey);
    float keyInfluence = 1.0 - keepAlpha;

    if (uKeyColor.g >= uKeyColor.r && uKeyColor.g >= uKeyColor.b) {
        float otherMax = max(source.r, source.b);
        float spillAmount = max(source.g - otherMax, 0.0) * clamp(uSpill, 0.0, 1.0);
        source.g = max(0.0, source.g - spillAmount * keyInfluence);
    } else if (uKeyColor.r >= uKeyColor.g && uKeyColor.r >= uKeyColor.b) {
        float otherMax = max(source.g, source.b);
        float spillAmount = max(source.r - otherMax, 0.0) * clamp(uSpill, 0.0, 1.0);
        source.r = max(0.0, source.r - spillAmount * keyInfluence);
    } else {
        float otherMax = max(source.r, source.g);
        float spillAmount = max(source.b - otherMax, 0.0) * clamp(uSpill, 0.0, 1.0);
        source.b = max(0.0, source.b - spillAmount * keyInfluence);
    }

    source.a *= keepAlpha;
    gl_FragColor = source;
}
