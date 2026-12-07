package com.brickforge.game.render;

/** GLSL ES 3.00 gölgelendiricileri. */
final class Shaders {
    private Shaders() {}

    /** Ortak ışıklandırma: güneş, yarım küre ortam ışığı, PCF gölge, fener, sis. */
    static final String LIGHTING =
            "uniform sampler2D uTex;\n" +
            "uniform highp sampler2DShadow uShadow;\n" +
            "uniform vec3 uSunDir;\n" +
            "uniform vec3 uSunCol;\n" +
            "uniform vec3 uSkyAmb;\n" +
            "uniform vec3 uGroundAmb;\n" +
            "uniform vec3 uFogCol;\n" +
            "uniform float uFogDensity;\n" +
            "uniform vec3 uCamPos;\n" +
            "uniform float uShadowOn;\n" +
            "uniform float uShadowTexel;\n" +
            "uniform vec3 uLantern;\n" +
            "uniform float uLanternOn;\n" +
            "float shadowAt(vec4 lp){\n" +
            "  vec3 c = lp.xyz / lp.w * 0.5 + 0.5;\n" +
            "  if (c.x <= 0.001 || c.x >= 0.999 || c.y <= 0.001 || c.y >= 0.999 || c.z >= 1.0) return 1.0;\n" +
            "  float o = uShadowTexel; float b = c.z - 0.0012;\n" +
            "  float s = texture(uShadow, vec3(c.xy + vec2(-o, -o), b));\n" +
            "  s += texture(uShadow, vec3(c.xy + vec2( o, -o), b));\n" +
            "  s += texture(uShadow, vec3(c.xy + vec2(-o,  o), b));\n" +
            "  s += texture(uShadow, vec3(c.xy + vec2( o,  o), b));\n" +
            "  return s * 0.25;\n" +
            "}\n" +
            "vec3 shade(vec3 alb, vec3 n, float ao, float sky, vec3 wpos, vec4 lp){\n" +
            "  float ndl = max(dot(n, uSunDir), 0.0);\n" +
            "  float sh = uShadowOn > 0.5 ? shadowAt(lp) : 1.0;\n" +
            "  sh = min(sh, mix(0.25, 1.0, sky));\n" +
            "  vec3 amb = mix(uGroundAmb, uSkyAmb, n.y * 0.5 + 0.5) * (0.45 + 0.55 * sky);\n" +
            "  vec3 light = amb * ao + uSunCol * ndl * sh * (0.6 + 0.4 * ao);\n" +
            "  if (uLanternOn > 0.0) {\n" +
            "    vec3 L = uLantern - wpos; float d = length(L);\n" +
            "    float k = max(0.0, 1.0 - d / 10.0); k *= k;\n" +
            "    light += vec3(1.0, 0.70, 0.38) * uLanternOn * k * (0.35 + 0.65 * max(dot(n, L / max(d, 0.001)), 0.0)) * ao;\n" +
            "  }\n" +
            "  return alb * light;\n" +
            "}\n" +
            "vec3 fog(vec3 col, vec3 wpos){\n" +
            "  float d = distance(wpos, uCamPos);\n" +
            "  float f = 1.0 - exp(-pow(d * uFogDensity, 1.7));\n" +
            "  return mix(col, uFogCol, clamp(f, 0.0, 1.0));\n" +
            "}\n";

    static final String CHUNK_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec2 aUV;\n" +
            "layout(location=2) in vec4 aNrmAO;\n" +
            "layout(location=3) in vec4 aCol;\n" +
            "uniform mat4 uVP;\n" +
            "uniform mat4 uLightVP;\n" +
            "uniform float uTime;\n" +
            "uniform float uWater;\n" +
            "out vec2 vUV; out vec3 vN; out float vAO; out vec3 vCol; out float vSky; out vec3 vWorld; out vec4 vLight;\n" +
            "void main(){\n" +
            "  vec3 p = aPos;\n" +
            "  float a = aCol.a * 255.0;\n" +
            "  float sway = a > 127.5 ? 1.0 : 0.0;\n" +
            "  vSky = clamp((a - sway * 128.0) / 127.0, 0.0, 1.0);\n" +
            "  if (sway > 0.5) {\n" +
            "    if (uWater > 0.5) { p.y += (sin(uTime * 1.6 + p.x * 0.9 + p.z * 0.4) * 0.035 + sin(uTime * 2.3 + p.z * 1.3) * 0.025) * step(0.01, fract(p.y)); }\n" +
            "    else { p.x += sin(uTime * 1.7 + p.x * 0.7 + p.z * 0.5) * 0.045; p.z += cos(uTime * 1.3 + p.z * 0.6 + p.x * 0.3) * 0.035; }\n" +
            "  }\n" +
            "  vUV = aUV; vN = normalize(aNrmAO.xyz * 2.0 - 1.0); vAO = aNrmAO.w; vCol = aCol.rgb; vWorld = p;\n" +
            "  vLight = uLightVP * vec4(p + vN * 0.05, 1.0);\n" +
            "  gl_Position = uVP * vec4(p, 1.0);\n" +
            "}\n";

    static final String CHUNK_FS =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec2 vUV; in vec3 vN; in float vAO; in vec3 vCol; in float vSky; in vec3 vWorld; in vec4 vLight;\n" +
            "uniform float uBlend;\n" +
            LIGHTING +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec4 t = texture(uTex, vUV);\n" +
            "  if (uBlend < 0.5 && t.a < 0.5) discard;\n" +
            "  if (uBlend > 0.5 && t.a < 0.02) discard;\n" +
            "  vec3 col = shade(t.rgb * vCol, vN, vAO, vSky, vWorld, vLight);\n" +
            "  frag = vec4(fog(col, vWorld), uBlend > 0.5 ? t.a : 1.0);\n" +
            "}\n";

    static final String WATER_FS =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec2 vUV; in vec3 vN; in float vAO; in vec3 vCol; in float vSky; in vec3 vWorld; in vec4 vLight;\n" +
            "uniform float uTime;\n" +
            "uniform vec3 uSkyTop;\n" +
            LIGHTING +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec3 V = normalize(uCamPos - vWorld);\n" +
            "  vec3 n = vN;\n" +
            "  if (n.y > 0.5) {\n" +
            "    float w1 = sin(vWorld.x * 2.1 + uTime * 1.9) + sin(vWorld.z * 1.7 - uTime * 1.4);\n" +
            "    float w2 = sin((vWorld.x + vWorld.z) * 3.3 + uTime * 2.6);\n" +
            "    n = normalize(vec3(cos(vWorld.x * 2.1 + uTime * 1.9) * 0.08 + w2 * 0.03, 1.0, cos(vWorld.z * 1.7 - uTime * 1.4) * 0.08 + w1 * 0.02));\n" +
            "  }\n" +
            "  float fres = pow(1.0 - max(dot(n, V), 0.0), 3.0);\n" +
            "  vec3 deep = vec3(0.07, 0.24, 0.36), shallow = vec3(0.16, 0.46, 0.55);\n" +
            "  float sh = uShadowOn > 0.5 ? shadowAt(vLight) : 1.0;\n" +
            "  vec3 base = mix(shallow, deep, 0.6) * (uSkyAmb * 0.9 + uSunCol * 0.5 * sh);\n" +
            "  vec3 refl = uSkyTop * 1.1;\n" +
            "  vec3 H = normalize(uSunDir + V);\n" +
            "  float spec = pow(max(dot(n, H), 0.0), 180.0) * 2.5 * sh;\n" +
            "  vec3 col = mix(base, refl, clamp(fres, 0.08, 0.85)) + uSunCol * spec;\n" +
            "  float tex = texture(uTex, vUV + vec2(uTime * 0.01, uTime * 0.007)).r;\n" +
            "  col *= 0.92 + tex * 0.12;\n" +
            "  float alpha = mix(0.68, 0.92, fres);\n" +
            "  frag = vec4(fog(col, vWorld), alpha);\n" +
            "}\n";

    static final String BOX_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec3 aNrm;\n" +
            "layout(location=2) in vec2 aUV;\n" +
            "layout(location=3) in vec4 aCol;\n" +
            "uniform mat4 uVP;\n" +
            "uniform mat4 uLightVP;\n" +
            "out vec2 vUV; out vec3 vN; out vec4 vCol; out vec3 vWorld; out vec4 vLight;\n" +
            "void main(){\n" +
            "  vUV = aUV; vN = aNrm; vCol = aCol; vWorld = aPos;\n" +
            "  vLight = uLightVP * vec4(aPos + aNrm * 0.04, 1.0);\n" +
            "  gl_Position = uVP * vec4(aPos, 1.0);\n" +
            "}\n";

    static final String BOX_FS =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec2 vUV; in vec3 vN; in vec4 vCol; in vec3 vWorld; in vec4 vLight;\n" +
            "uniform float uUnlit;\n" +
            "uniform float uCrack;\n" +
            LIGHTING +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  vec4 t = texture(uTex, vUV);\n" +
            "  if (uCrack > 0.0) {\n" +
            "    if (t.a < 0.02 || t.a < 1.0 - uCrack) discard;\n" +
            "    frag = vec4(0.08, 0.06, 0.05, 0.75); return;\n" +
            "  }\n" +
            "  if (t.a < 0.3) discard;\n" +
            "  vec3 alb = t.rgb * vCol.rgb;\n" +
            "  vec3 col = uUnlit > 0.5 ? alb : shade(alb, normalize(vN), 1.0, 1.0, vWorld, vLight);\n" +
            "  frag = vec4(fog(col, vWorld), vCol.a * t.a);\n" +
            "}\n";

    static final String SHADOW_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "uniform mat4 uLightVP;\n" +
            "void main(){ gl_Position = uLightVP * vec4(aPos, 1.0); }\n";

    static final String SHADOW_FS =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "out vec4 frag;\n" +
            "void main(){ frag = vec4(1.0); }\n";

    static final String SKY_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec2 aPos;\n" +
            "out vec2 vNdc;\n" +
            "void main(){ vNdc = aPos; gl_Position = vec4(aPos, 0.9999, 1.0); }\n";

    static final String SKY_FS =
            "#version 300 es\n" +
            "precision highp float;\n" +
            "in vec2 vNdc;\n" +
            "uniform mat4 uInvVP;\n" +
            "uniform vec3 uCamPos;\n" +
            "uniform vec3 uSunDir;\n" +
            "uniform vec3 uSkyTop;\n" +
            "uniform vec3 uSkyHorizon;\n" +
            "uniform vec3 uSunCol;\n" +
            "uniform float uTime;\n" +
            "uniform float uCloud;\n" +
            "uniform float uNight;\n" +
            "out vec4 frag;\n" +
            "float hash(vec2 p){ return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\n" +
            "float vnoise(vec2 p){ vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);\n" +
            "  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y); }\n" +
            "float fbm(vec2 p){ float s = 0.0, a = 0.5; for (int i = 0; i < 4; i++){ s += vnoise(p) * a; p *= 2.07; a *= 0.5; } return s; }\n" +
            "void main(){\n" +
            "  vec4 w = uInvVP * vec4(vNdc, 1.0, 1.0);\n" +
            "  vec3 d = normalize(w.xyz / w.w - uCamPos);\n" +
            "  float h = clamp(d.y, -1.0, 1.0);\n" +
            "  vec3 col = mix(uSkyHorizon, uSkyTop, pow(clamp(h, 0.0, 1.0), 0.55));\n" +
            "  if (h < 0.0) col = mix(uSkyHorizon, uSkyHorizon * 0.55, clamp(-h * 3.0, 0.0, 1.0));\n" +
            "  float sd = max(dot(d, uSunDir), 0.0);\n" +
            "  col += uSunCol * (pow(sd, 900.0) * 6.0 + pow(sd, 12.0) * 0.25) * (1.0 - uCloud * 0.6);\n" +
            "  float md = max(dot(d, -uSunDir), 0.0);\n" +
            "  col += vec3(0.85, 0.9, 1.0) * pow(md, 1500.0) * 3.0 * uNight;\n" +
            "  if (uNight > 0.01 && h > 0.0) { vec2 sp = floor(d.xz / (d.y + 0.3) * 180.0); float st = step(0.997, hash(sp)); col += vec3(st) * uNight * h; }\n" +
            "  if (h > 0.01) {\n" +
            "    vec2 cp = d.xz / d.y * 60.0 + vec2(uTime * 0.6, uTime * 0.25);\n" +
            "    float c = fbm(cp * 0.018);\n" +
            "    float cover = smoothstep(0.62 - uCloud * 0.32, 0.9 - uCloud * 0.2, c);\n" +
            "    vec3 cc = mix(vec3(1.0), vec3(0.62, 0.64, 0.68), uCloud) * (uSunCol * 0.6 + uSkyTop * 0.6 + 0.08);\n" +
            "    col = mix(col, cc, cover * smoothstep(0.0, 0.18, h) * 0.95);\n" +
            "  }\n" +
            "  frag = vec4(col, 1.0);\n" +
            "}\n";

    static final String PART_VS =
            "#version 300 es\n" +
            "layout(location=0) in vec3 aPos;\n" +
            "layout(location=1) in vec4 aCol;\n" +
            "layout(location=2) in float aSize;\n" +
            "uniform mat4 uVP;\n" +
            "uniform float uScreenH;\n" +
            "uniform vec3 uLightMul;\n" +
            "out vec4 vCol;\n" +
            "void main(){\n" +
            "  vec4 p = uVP * vec4(aPos, 1.0);\n" +
            "  gl_Position = p;\n" +
            "  float s = abs(aSize);\n" +
            "  gl_PointSize = clamp(s * uScreenH * 0.9 / max(p.w, 0.1), 1.0, 96.0);\n" +
            "  vCol = vec4(aSize < 0.0 ? aCol.rgb : aCol.rgb * uLightMul, aCol.a);\n" +
            "}\n";

    static final String PART_FS =
            "#version 300 es\n" +
            "precision mediump float;\n" +
            "in vec4 vCol;\n" +
            "uniform float uLines;\n" +
            "out vec4 frag;\n" +
            "void main(){\n" +
            "  if (uLines > 0.5) { frag = vCol; return; }\n" +
            "  vec2 c = gl_PointCoord - 0.5;\n" +
            "  float d = dot(c, c);\n" +
            "  if (d > 0.25) discard;\n" +
            "  frag = vec4(vCol.rgb, vCol.a * smoothstep(0.25, 0.12, d));\n" +
            "}\n";
}
