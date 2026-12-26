#version 100
precision highp float;
uniform sampler2D uTexSampler;
uniform float uProgress;
uniform float uMode;
uniform float uIncoming;
varying vec2 vTexSamplingCoord;

void main() {
    vec4 source = texture2D(uTexSampler, vTexSamplingCoord);
    float progress = clamp(uProgress, 0.0, 1.0);
    float alpha = 1.0;

    if (uMode < 0.5) {
        alpha = uIncoming > 0.5 ? progress : (1.0 - progress);
    } else {
        float feather = 0.012;
        float wipe = 1.0 - smoothstep(progress - feather, progress + feather, vTexSamplingCoord.x);
        alpha = uIncoming > 0.5 ? wipe : (1.0 - wipe);
    }

    source.a *= clamp(alpha, 0.0, 1.0);
    gl_FragColor = source;
}
