#version 300 es
precision highp float;
in vec2 vUv;
out vec4 outColor;

uniform sampler2D uColor;
uniform sampler2D uCoc;
uniform sampler2D uProtect;
uniform vec2 uTexel;
uniform int uSamples;
uniform float uMaxRadius;

const float GOLDEN = 2.39996323;

void main() {
    float baseCoc = texture(uCoc, vUv).r * texture(uProtect, vUv).r;
    vec3 acc = texture(uColor, vUv).rgb;
    float wsum = 1.0;

    float rot = fract(sin(dot(vUv, vec2(12.9898, 78.233))) * 43758.5453) * 6.28318;

    for (int i = 1; i <= 128; i++) {
        if (i > uSamples) break;
        float t = float(i) / float(uSamples);
        float r = sqrt(t) * uMaxRadius;
        float ang = float(i) * GOLDEN + rot;
        vec2 off = vec2(cos(ang), sin(ang)) * r * uTexel;

        float sCoc = texture(uCoc, vUv + off).r * texture(uProtect, vUv + off).r;
        // scatter-as-gather: প্রতিবেশীর রেডিয়াস এখান পর্যন্ত পৌঁছালে সে অবদান রাখে
        float w = smoothstep(r - 1.5, r + 1.5, sCoc);
        acc += texture(uColor, vUv + off).rgb * w;
        wsum += w;
    }
    outColor = vec4(acc / wsum, baseCoc);
}
