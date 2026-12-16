package com.stenosi.thirsttracker.water

internal object GlassShaders {
    const val BLUR_FRAGMENT = """#version 300 es
precision mediump float;
uniform sampler2D uSource;
uniform vec2 uStep;
out vec4 outColor;
void main() {
    vec2 uv = gl_FragCoord.xy / vec2(textureSize(uSource, 0));
    vec3 c = texture(uSource, uv).rgb * 0.227;
    c += (texture(uSource, uv + uStep * 1.385).rgb + texture(uSource, uv - uStep * 1.385).rgb) * 0.316;
    c += (texture(uSource, uv + uStep * 3.231).rgb + texture(uSource, uv - uStep * 3.231).rgb) * 0.070;
    outColor = vec4(c, 1.0);
}
"""

    // Un rettangolo un po' più grande della lastra, per farci stare l'ombra.
    const val PANE_VERTEX = """#version 300 es
uniform vec2 uRes;
uniform vec4 uRect;
uniform float uDp;
void main() {
    vec2 corner = vec2(float(gl_VertexID & 1), float(gl_VertexID >> 1));
    float pad = 22.0 * uDp;
    vec2 p = uRect.xy - pad + corner * (uRect.zw + 2.0 * pad);
    gl_Position = vec4(p / uRes * 2.0 - 1.0, 0.0, 1.0);
}
"""

    const val PANE_FRAGMENT = """#version 300 es
precision highp float;
uniform vec2 uRes;
uniform vec4 uRect;
uniform float uRadius;
uniform float uPress;
uniform vec2 uTouch;
uniform float uAlpha;
uniform float uPanel;
uniform float uDp;
uniform vec2 uTilt;
uniform sampler2D uSharp;
uniform sampler2D uSoft;
out vec4 outColor;

float box(vec2 p, vec2 half_, float r) {
    vec2 q = abs(p) - half_ + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

vec3 look(vec2 pos, float softness) {
    vec2 uv = clamp(pos / uRes, 0.001, 0.999);
    return mix(texture(uSharp, uv).rgb, texture(uSoft, uv).rgb, softness);
}

void main() {
    vec2 half_ = uRect.zw * 0.5;
    vec2 p = gl_FragCoord.xy - uRect.xy - half_;
    float d = box(p, half_, uRadius);

    float shadow = 0.28 * exp(-max(d, 0.0) / (7.0 * uDp)) * smoothstep(-1.0, 1.0, d);
    float inside = 1.0 - smoothstep(-0.8, 0.8, d);
    if (inside <= 0.0) {
        outColor = vec4(0.0, 0.0, 0.0, shadow * uAlpha);
        return;
    }

    vec2 e = vec2(1.0, 0.0);
    vec2 n = normalize(vec2(box(p + e.xy, half_, uRadius) - box(p - e.xy, half_, uRadius),
                            box(p + e.yx, half_, uRadius) - box(p - e.yx, half_, uRadius)) + 1e-5);

    // Bordo bombato: verso il margine la luce si piega sempre di più (profilo a quarto di cerchio).
    float bevel = min(mix(24.0, 30.0, uPanel) * uDp, min(half_.x, half_.y));
    float t = clamp(1.0 + d / bevel, 0.0, 1.0);
    float bend = 1.0 - sqrt(max(1.0 - t * t, 0.0));
    float strength = bevel * (1.7 + 0.6 * uPress);

    // Al centro una leggera lente d'ingrandimento, più decisa quando si preme.
    vec2 base = gl_FragCoord.xy - p * (0.06 + 0.06 * uPress) * (1.0 - uPanel);
    float softness = mix(0.18 * (1.0 - bend), 1.0, uPanel);
    vec2 shift = -n * bend * strength;
    // Aberrazione cromatica: i colori si piegano in modo leggermente diverso.
    vec3 c = vec3(look(base + shift * 1.17, softness).r,
                  look(base + shift, softness).g,
                  look(base + shift * 0.83, softness).b);

    float lum = dot(c, vec3(0.299, 0.587, 0.114));
    c = mix(vec3(lum), c, 1.08);
    // Il vetro si adatta: scurisce lo sfondo chiaro e schiarisce quello scuro.
    // Scurisce appena dove lo sfondo è chiaro, per tenere leggibile la scritta.
    c = mix(c, vec3(0.0, 0.10, 0.20), smoothstep(0.35, 0.85, lum) * 0.14 * (1.0 - bend));
    c += 0.025;
    c = mix(c, vec3(0.03, 0.11, 0.20), 0.56 * uPanel);

    // Luce speculare sul filo del vetro: in alto a sinistra e di riflesso in basso a destra.
    vec2 light = normalize(vec2(-0.55 - uTilt.x * 1.2, 0.83 - uTilt.y * 0.6));
    float facing = dot(n, light);
    float edge = 1.0 - smoothstep(0.4 * uDp, 1.6 * uDp, -d);
    float spec = pow(max(facing, 0.0), 3.0) + 0.7 * pow(max(-facing, 0.0), 4.0);
    c += edge * (0.18 + 0.85 * spec);
    float glow = exp(d / (5.0 * uDp));
    c += vec3(0.75, 0.90, 1.0) * glow * (0.05 + 0.18 * spec);

    // Toccandolo il vetro si illumina da sotto il dito.
    float near_ = exp(-dot(gl_FragCoord.xy - uTouch, gl_FragCoord.xy - uTouch) / (900.0 * uDp * uDp));
    c += vec3(0.85, 0.95, 1.0) * uPress * (near_ * 0.45 + 0.07) * (1.0 - uPanel);

    float a = inside * uAlpha;
    outColor = vec4(c * a, a + shadow * uAlpha * (1.0 - a));
}
"""
}
