#version 300 es
precision highp float;
in vec2 vUv;
out vec4 outColor;

uniform sampler2D uSharp;
uniform sampler2D uBlur;
uniform sampler2D uAlpha;
uniform sampler2D uBleed;

void main() {
    vec3 sharp = texture(uSharp, vUv).rgb;
    vec3 blur  = texture(uBlur, vUv).rgb;
    vec3 bleed = texture(uBleed, vUv).rgb;
    float a = smoothstep(0.15, 0.85, texture(uAlpha, vUv).r);

    // এজে হ্যালো এড়াতে ব্লিড করা ব্যাকগ্রাউন্ড রং
    vec3 edge = mix(blur, bleed, 0.35);
    vec3 col = mix(edge, sharp, a);

    // ব্যাকগ্রাউন্ডে হালকা ডিস্যাচুরেশন + হাইলাইট লিফট
    float luma = dot(blur, vec3(0.2126, 0.7152, 0.0722));
    vec3 graded = mix(blur, vec3(luma), 0.08) + 0.02;
    col = mix(mix(col, graded, 1.0 - a), sharp, a * a);

    outColor = vec4(col, 1.0);
}
