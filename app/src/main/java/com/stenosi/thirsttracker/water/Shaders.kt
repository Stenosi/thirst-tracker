package com.stenosi.thirsttracker.water

internal object Shaders {
    const val SCENE_VERTEX = """#version 300 es
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
}
"""

    const val SCENE_FRAGMENT = """#version 300 es
precision highp float;

uniform vec2 uRes;
uniform float uTime;
uniform vec2 uUp;
uniform float uLevel;
uniform float uFlat;
uniform float uFill;
uniform vec2 uChord;
uniform float uSway;
uniform float uSurgeScale;
uniform sampler2D uSurge;
uniform vec2 uTilt;
uniform sampler2D uRipple;

out vec4 outColor;

const float PI = 3.14159265;

float ripple(vec2 uv) { return texture(uRipple, clamp(uv, 0.0, 1.0)).r; }

float surge(float u) { return texture(uSurge, vec2(clamp(u, 0.0, 1.0), 0.5)).r * uSurgeScale; }

vec2 rippleSlope(vec2 uv) {
    vec2 e = vec2(1.0 / 64.0, 1.0 / 128.0);
    return vec2(ripple(uv + vec2(e.x, 0.0)) - ripple(uv - vec2(e.x, 0.0)),
                ripple(uv + vec2(0.0, e.y)) - ripple(uv - vec2(0.0, e.y)));
}

// Caustiche: creste sottili ottenute da onde che si deformano a vicenda.
float caustic(vec2 p, float t) {
    vec2 i = p;
    float c = 0.0;
    for (int n = 1; n < 4; n++) {
        float k = t * (1.0 - 0.22 * float(n));
        i = p + vec2(cos(k - i.x) + sin(k + i.y), sin(k - i.y) + cos(k + i.x));
        c += 1.0 / length(vec2(sin(i.x + k), cos(i.y + k)) + 0.45);
    }
    return pow(clamp(c / 4.2, 0.0, 1.0), 4.0);
}

vec2 hash2(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.xx + q.yz) * q.zy);
}

// Rete di luce sul fondo, senza ripetizioni: i bordi tra celle che si muovono.
float causticNet(vec2 p, float t) {
    p += 0.35 * vec2(sin(p.y * 1.3 + t), cos(p.x * 1.1 - t * 0.8));
    vec2 cell = floor(p);
    vec2 f = fract(p);
    float first = 8.0;
    float second = 8.0;
    for (int y = -1; y <= 1; y++) {
        for (int x = -1; x <= 1; x++) {
            vec2 o = vec2(float(x), float(y));
            vec2 h = hash2(cell + o);
            vec2 point = o + 0.5 + 0.4 * sin(t * (0.7 + h) + 6.2831 * h);
            float d = length(point - f);
            if (d < first) { second = first; first = d; }
            else if (d < second) { second = d; }
        }
    }
    float edge = 1.0 - smoothstep(0.0, 0.45, second - first);
    return edge * edge * edge;
}

vec3 airColor(vec2 p) {
    float g = gl_FragCoord.y / uRes.y;
    vec3 c = mix(vec3(0.015, 0.045, 0.085), vec3(0.045, 0.115, 0.19), g);
    // Riflessi verticali del vetro.
    float x = p.x + uTilt.x * 0.04;
    c += vec3(0.05, 0.08, 0.11) * exp(-pow((x + 0.36) * 17.0, 2.0));
    c += vec3(0.03, 0.05, 0.07) * exp(-pow((x - 0.41) * 38.0, 2.0));
    return c;
}

vec3 bodyColor(vec2 p, float depth, float s, vec2 slope) {
    vec3 shallow = vec3(0.13, 0.68, 0.90);
    vec3 mid = vec3(0.02, 0.37, 0.70);
    vec3 deep = vec3(0.008, 0.095, 0.29);
    vec3 c = mix(shallow, mid, 1.0 - exp(-depth * 4.5));
    c = mix(c, deep, smoothstep(0.15, 1.6, depth));

    // Rifrazione: ciò che sta dietro appare spostato dalle onde.
    vec2 bent = p - vec2(uUp.y, -uUp.x) * uSway + slope * 1.6 + vec2(sin(p.y * 9.0 + uTime * 1.3), cos(p.x * 11.0 + uTime)) * 0.004;
    c += vec3(0.02, 0.07, 0.09) * exp(-pow((bent.x + 0.36) * 15.0, 2.0));
    c += vec3(0.01, 0.05, 0.07) * exp(-pow((bent.x - 0.41) * 30.0, 2.0));

    vec2 warped = bent + 0.07 * vec2(sin(bent.y * 4.3 + sin(bent.x * 2.9) * 2.0 + uTime * 0.21),
                                     sin(bent.x * 3.7 + bent.y * 2.3 - uTime * 0.17));
    float light = caustic(warped * 11.0, uTime * 0.75);
    c += vec3(0.30, 0.62, 0.68) * light * exp(-depth * 2.4) * 0.55;

    // Lame di luce che scendono dal pelo dell'acqua.
    float rays = sin((s - uSway + slope.x * 2.0) * 21.0 + uTime * 0.7) * sin((s - depth * 0.18) * 33.0 - uTime * 0.45);
    c += vec3(0.10, 0.30, 0.38) * max(rays, 0.0) * exp(-depth * 3.0) * 0.6;
    return c;
}

// La superficie vista dall'alto (o di scorcio): riflesso, trasparenza e luccichii.
vec3 surfaceColor(vec2 uv, vec2 p, float viewDepth, float flatView) {
    vec2 slope = rippleSlope(uv);
    vec2 swell = vec2(
        cos(uv.x * 17.0 + uTime * 1.1) + cos((uv.x + uv.y) * 29.0 - uTime * 1.7),
        cos(uv.y * 23.0 - uTime * 0.9) + cos((uv.y - uv.x) * 31.0 + uTime * 1.4)) * mix(0.028, 0.014, flatView);
    vec3 n = normalize(vec3(-slope * 38.0 - swell, 1.0));

    vec3 lightDir = normalize(vec3(-0.35 - uTilt.x * 1.4, 0.55 - uTilt.y * 1.4, 0.75));
    vec3 view = normalize(vec3(mix(vec2(0.0, -0.75), -p * 0.35, flatView), 1.0));
    float fresnel = 0.04 + 0.96 * pow(1.0 - clamp(dot(n, view), 0.0, 1.0), 3.0);

    // Il fondo, visto attraverso l'acqua: più profondo quando hai bevuto di più.
    vec2 bed = p - n.xy * (0.05 + 0.12 * viewDepth);
    float light = flatView < 0.999 ? caustic(bed * 12.0, uTime * 0.7) : 0.0;
    if (flatView > 0.001) {
        float net = causticNet(bed * 6.5, uTime * 0.9) * 0.75 + causticNet(bed * 11.0 + 7.3, uTime * 1.2) * 0.35;
        light = mix(light, net, flatView);
    }
    vec3 shallow = vec3(0.10, 0.62, 0.82);
    vec3 deep = vec3(0.008, 0.19, 0.45);
    vec3 under = mix(shallow, deep, viewDepth);
    under += vec3(0.42, 0.72, 0.70) * light * mix(0.75, 0.30, viewDepth);
    under *= 1.0 - 0.35 * dot(p, p) * flatView;

    vec3 r = reflect(-view, n);
    vec3 sky = mix(vec3(0.10, 0.28, 0.45), vec3(0.72, 0.90, 1.0), smoothstep(-0.2, 0.9, r.y));
    vec3 c = mix(under, sky, clamp(fresnel + 0.06, 0.0, 1.0));

    float spec = pow(max(dot(r, lightDir), 0.0), 90.0);
    float glint = pow(max(dot(r, lightDir), 0.0), 14.0);
    c += vec3(1.0) * spec * 0.95 + vec3(0.35, 0.55, 0.65) * glint * 0.22;
    c += vec3(0.55, 0.80, 0.90) * clamp(length(slope) * 9.0, 0.0, 0.25);

    // Il riflesso morbido di una finestra, che scorre quando muovi il telefono.
    vec2 w = p + uTilt * 0.9 + n.xy * 0.35 - vec2(-0.14, 0.42);
    float window = exp(-dot(w * vec2(3.2, 1.7), w * vec2(3.2, 1.7)));
    c += vec3(0.55, 0.75, 0.85) * window * 0.34 * flatView;
    return c;
}

void main() {
    vec2 p = (gl_FragCoord.xy - 0.5 * uRes) / uRes.x;
    float px = 1.0 / uRes.x;
    vec2 tangent = vec2(uUp.y, -uUp.x);
    float s = dot(p, tangent);
    float d = dot(p, uUp);
    float u = clamp((s - uChord.x) / (uChord.y - uChord.x), 0.0, 1.0);

    float slosh = surge(u);
    float wet = step(0.001, uFill);
    float idle = sin(s * 14.0 + uTime * 1.9) * 0.0022 + sin(s * 23.0 - uTime * 2.6) * 0.0014;

    // Spessore apparente della superficie: cresce inclinando il telefono all'indietro,
    // fino a riempire lo schermo quando è appoggiato sul tavolo.
    float flatView = smoothstep(0.62, 0.95, uFlat);
    float halfBand = 0.024 + 0.085 * smoothstep(0.0, 0.7, uFlat) + flatView * flatView * 2.6;

    float front = uLevel - halfBand + slosh + idle + ripple(vec2(u, 0.06));
    float back = uLevel + halfBand + surge(mix(u, 0.5, 0.12)) * 0.8 - idle * 0.8 + ripple(vec2(u, 0.94));

    vec3 color = airColor(p);
    // Alone di luce sopra l'acqua.
    color += vec3(0.02, 0.10, 0.14) * exp(-max(d - back, 0.0) * 22.0) * wet;

    // Sul tavolo l'acqua che finisce si ritira verso lo scarico, invece di sbiadire.
    float reach = smoothstep(0.0, 0.16, uFill) * (uRes.y / uRes.x + 0.2);
    float shore = length(p - vec2(0.0, -0.25)) - reach
        + 0.025 * sin(p.x * 21.0 + uTime) * sin(p.y * 17.0 - uTime * 0.7);
    float puddle = mix(1.0, smoothstep(px * 2.0, -px * 2.0, shore), flatView * step(uFill, 0.1599));

    float inSurface = smoothstep(-px, px, back - d) * wet * puddle;
    if (inSurface > 0.0) {
        float v = clamp((d - front) / max(back - front, 0.001), 0.0, 1.0);
        vec2 screenUv = vec2(p.x + 0.5, gl_FragCoord.y / uRes.y);
        vec2 uv = mix(vec2(u, v), screenUv, flatView);
        float viewDepth = mix(0.15 + 0.2 * (1.0 - v), uFill, flatView);
        vec3 top = surfaceColor(uv, p, viewDepth, flatView);
        float rim = smoothstep(4.0 * px, 0.0, abs(back - d)) * (1.0 - flatView);
        top += vec3(0.45, 0.70, 0.82) * rim;
        top += vec3(0.5, 0.8, 0.9) * exp(-abs(shore) * 70.0) * flatView * step(uFill, 0.1599);
        color = mix(color, top, inSurface);
    }

    float inBody = smoothstep(-px, px, front - d) * wet * puddle;
    if (inBody > 0.0) {
        float depth = max(front - d, 0.0);
        vec2 slope = rippleSlope(vec2(u, 0.06 + depth * 0.5)) * exp(-depth * 4.0);
        // A schermo pieno la luce arriva più in basso, così la trama resta visibile ovunque.
        float full = smoothstep(0.93, 1.0, uFill);
        float lit = mix(depth, max(depth - 0.4, 0.0) * 0.3, full);
        vec3 water = bodyColor(p, lit, s, slope);
        color = mix(color, water, inBody);
    }

    // Menisco e linea di riflesso sul bordo anteriore.
    float edge = abs(d - front);
    float meniscus = smoothstep(5.0 * px, 0.0, edge) + 0.28 * exp(-edge * 110.0) * step(d, front);
    color += vec3(0.60, 0.88, 0.98) * meniscus * (1.0 - flatView) * wet;

    // Schiuma leggera dove l'ondata è alta e ripida.
    float crest = smoothstep(0.012, 0.05, abs(surge(u + 0.03) - surge(u - 0.03)));
    float froth = crest * exp(-abs(d - front) * 60.0) * (0.5 + 0.5 * sin(s * 190.0 + uTime * 9.0) * sin(d * 230.0));
    color += vec3(0.55, 0.75, 0.85) * froth * 0.5 * (1.0 - flatView) * wet;

    float noise = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
    color += (noise - 0.5) / 255.0;
    outColor = vec4(color, 1.0);
}
"""

    const val SPRITE_VERTEX = """#version 300 es
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aLocal;
layout(location = 2) in float aKind;
uniform float uHeight;
out vec2 vLocal;
out float vKind;
void main() {
    vLocal = aLocal;
    vKind = aKind;
    gl_Position = vec4(aPos.x * 2.0, aPos.y * 2.0 / uHeight, 0.0, 1.0);
}
"""

    // Colori premoltiplicati: la luce si somma, le ombre coprono.
    const val SPRITE_FRAGMENT = """#version 300 es
precision mediump float;
in vec2 vLocal;
in float vKind;
out vec4 outColor;
void main() {
    vec2 q = vLocal;
    // In volo la goccia ha la testa tonda e la coda affilata.
    if (vKind > 3.5) q.x /= mix(0.12, 1.0, smoothstep(-1.0, 0.45, q.y));
    float r = length(q);
    float aa = fwidth(r);
    float mask = 1.0 - smoothstep(1.0 - aa, 1.0, r);
    if (mask <= 0.0) discard;
    float shine = 1.0 - smoothstep(0.08, 0.30, length(vLocal - vec2(-0.34, 0.40)));
    vec4 c;
    if (vKind < 1.5 || vKind > 3.5) {
        // Acqua in volo: trasparente al centro, bordo che riflette, luce raccolta sul lato opposto.
        float rim = smoothstep(0.45, 1.0, r);
        float caustic = smoothstep(0.1, 0.9, dot(q, vec2(0.6, -0.55))) * (1.0 - smoothstep(0.7, 0.98, r));
        float streak = (1.0 - smoothstep(0.04, 0.16, abs(q.x + 0.42))) * (1.0 - smoothstep(0.2, 0.7, abs(q.y - 0.1)));
        if (vKind < 1.5) streak = shine;
        vec3 body = mix(vec3(0.22, 0.66, 0.90), vec3(0.05, 0.32, 0.58), rim);
        float a = mix(0.45, 0.88, rim);
        vec3 rgb = body * a + vec3(0.55, 0.85, 0.95) * caustic * 0.75 + vec3(streak * 0.9);
        rgb += vec3(0.45, 0.70, 0.85) * smoothstep(0.82, 0.97, r) * 0.45;
        c = vec4(rgb, a);
    } else if (vKind < 2.5) {
        // Bollicina: quasi trasparente, con il bordo luminoso.
        float ring = smoothstep(0.55, 0.95, r);
        float a = ring * 0.50 + 0.05;
        c = vec4(vec3(0.65, 0.90, 1.0) * a + vec3(shine * 0.75), a);
    } else {
        // Goccia appoggiata al vetro: ombra in alto, luce raccolta in basso.
        float shade = smoothstep(0.1, 0.9, dot(vLocal, vec2(-0.3, 0.8)) + 0.25);
        float glow = smoothstep(0.0, 0.8, dot(vLocal, vec2(0.3, -0.85))) * (1.0 - smoothstep(0.75, 1.0, r));
        float a = 0.16 + 0.35 * shade * r + 0.25 * smoothstep(0.7, 1.0, r);
        c = vec4(vec3(0.30, 0.55, 0.70) * glow + vec3(shine * 0.85), a);
    }
    outColor = c * mask;
}
"""

    // Schizzi: ogni particella lascia una macchia morbida; dove le macchie si sommano è acqua.
    const val BLOB_VERTEX = """#version 300 es
layout(location = 0) in vec2 aPos;
layout(location = 1) in vec2 aLocal;
uniform float uHeight;
out vec2 vLocal;
void main() {
    vLocal = aLocal;
    gl_Position = vec4(aPos.x * 2.0, aPos.y * 2.0 / uHeight, 0.0, 1.0);
}
"""

    const val BLOB_FRAGMENT = """#version 300 es
precision mediump float;
in vec2 vLocal;
out vec4 outColor;
void main() {
    float r2 = dot(vLocal, vLocal);
    if (r2 >= 1.0) discard;
    float a = (1.0 - r2) * (1.0 - r2);
    outColor = vec4(a * 0.30);
}
"""

    const val MERGE_FRAGMENT = """#version 300 es
precision mediump float;
uniform sampler2D uField;
uniform vec2 uRes;
out vec4 outColor;
void main() {
    vec2 uv = gl_FragCoord.xy / uRes;
    vec2 e = 2.5 / vec2(textureSize(uField, 0));
    float f = texture(uField, uv).r;
    float mask = smoothstep(0.12, 0.19, f);
    if (mask <= 0.0) discard;
    vec2 g = vec2(texture(uField, uv + vec2(e.x, 0.0)).r - texture(uField, uv - vec2(e.x, 0.0)).r,
                  texture(uField, uv + vec2(0.0, e.y)).r - texture(uField, uv - vec2(0.0, e.y)).r);
    // Normale finta dalla pendenza del campo: dà ai grumi volume e riflessi.
    vec3 n = normalize(vec3(-g * 3.4, 0.35));
    float rim = 1.0 - smoothstep(0.16, 0.45, f);
    vec3 body = mix(vec3(0.03, 0.34, 0.66), vec3(0.16, 0.70, 0.92), clamp(n.y * 0.6 + 0.5, 0.0, 1.0));
    float spec = pow(max(dot(n, normalize(vec3(-0.45, 0.65, 0.6))), 0.0), 24.0);
    float low = pow(max(dot(n, normalize(vec3(0.4, -0.75, 0.5))), 0.0), 6.0);
    vec3 c = body + vec3(0.55, 0.85, 0.95) * rim * 0.55 + vec3(spec) * 0.85 + vec3(0.25, 0.55, 0.65) * low * 0.5;
    float a = mask * mix(0.92, 0.74, smoothstep(0.3, 0.9, f));
    outColor = vec4(c * a, a);
}
"""
}
