package com.example.engine3d

import android.opengl.GLES30
import android.util.Log

object ClimbingShaders {
    private const val TAG = "ClimbingShaders"

    // --- 1. Modern Photorealistic 3D Rock Cliff Shader ---
    // Seamless climate rock texture with anti-tiling rotated secondary sample, crisp derivative relief,
    // seasonal snow ledges, coastal/monsoon wetness sheen, hard-edge sunlight + cool sky hemisphere bounce.
    const val ROCK_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uMVP;
        uniform mat4 uModel;

        out vec3 vWorldPos;
        out vec3 vWorldNormal;
        out vec2 vUv;

        void main() {
            vec4 world = uModel * vec4(aPos, 1.0);
            vWorldPos = world.xyz;
            vWorldNormal = normalize(mat3(uModel) * aNormal);
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val ROCK_FRAGMENT = """#version 300 es
        precision mediump float;

        in vec3 vWorldPos;
        in vec3 vWorldNormal;
        in vec2 vUv;

        uniform sampler2D uRockTex;
        uniform sampler2D uRockMixTex;
        uniform sampler2D uGripTex;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbLow;
        uniform vec3 uAmbHigh;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uSnowCover;
        uniform float uEnableRimSss;
        uniform vec3 uClimberTorso;
        uniform vec3 uClimberLH;
        uniform vec3 uClimberRH;
        uniform float uHeatmapAlpha;
        uniform float uBrushActive;
        uniform vec3 uBrushPos;
        uniform float uBrushRadius;
        uniform vec3 uBrushColor;
        uniform float uAimActive;
        uniform vec3 uAimPos;
        uniform float uAimGrip;
        uniform float uTexTileScale;
        uniform float uWetBaseHeight;
        uniform float uWetness;
        uniform float uBumpStrength;
        uniform vec3 uRockTint;

        out vec4 fragColor;

        float luma(vec3 c) {
            return dot(c, vec3(0.299, 0.587, 0.114));
        }

        void main() {
            vec3 geomN = normalize(vWorldNormal);
            vec2 uvXY = vWorldPos.xy * uTexTileScale;
            // Anti-tiling blend using rotated offset sample
            vec2 uvRot = vec2(uvXY.x * 0.80 - uvXY.y * 0.60, uvXY.x * 0.60 + uvXY.y * 0.80) * 0.53 + vec2(0.37, 0.71);
            vec3 primaryA = texture(uRockTex, uvXY).rgb;
            vec3 primaryB = texture(uRockTex, uvRot).rgb;
            float tileMask = smoothstep(0.25, 0.75, sin(vWorldPos.x * 0.42 + vWorldPos.y * 0.31) * 0.5 + 0.5);
            vec3 primaryPhoto = mix(primaryA, primaryB, tileMask * 0.34);

            if (abs(geomN.y) > 0.42) {
                vec3 topSample = texture(uRockTex, vWorldPos.xz * uTexTileScale).rgb;
                primaryPhoto = mix(primaryPhoto, topSample, clamp((abs(geomN.y) - 0.42) * 1.9, 0.0, 0.82));
            }

            float wetZone = 0.0;
            vec3 baseRock = primaryPhoto;
            if (uWetBaseHeight > 0.01) {
                float waveNoise = sin(vWorldPos.x * 1.35) * 0.18;
                wetZone = 1.0 - smoothstep(uWetBaseHeight * 0.42 + waveNoise, uWetBaseHeight + waveNoise, vWorldPos.y);
                if (wetZone > 0.01) {
                    vec3 wetPhoto = texture(uRockMixTex, uvXY * 1.12).rgb;
                    baseRock = mix(primaryPhoto, wetPhoto, wetZone * 0.68);
                }
            }
            baseRock *= uRockTint;

            float rockLum = luma(baseRock);
            float localWet = clamp(max(uWetness, wetZone * 0.90), 0.0, 1.0);
            if (localWet > 0.02) {
                baseRock = mix(vec3(rockLum), baseRock, 1.18) * mix(1.0, 0.60, localWet);
            }

            // Crisp micro-relief bump from luminance derivatives
            float bScale = uBumpStrength * 0.15;
            vec3 dPosX = dFdx(vWorldPos);
            vec3 dPosY = dFdy(vWorldPos);
            float dLumX = dFdx(rockLum);
            float dLumY = dFdy(rockLum);
            vec3 bumpGrad = (dPosX * dLumX + dPosY * dLumY);
            float gLen = length(bumpGrad);
            vec3 N = gLen > 1e-5
                ? normalize(geomN - (bumpGrad / max(gLen, 0.015)) * clamp(gLen * bScale * 18.0, 0.0, 0.52))
                : geomN;

            // Live grip / chalk / edge curvature / baked directional cast shadow map
            vec4 gSample = texture(uGripTex, clamp(vUv, 0.0, 1.0));
            float grip = gSample.r;
            float chalk = gSample.g;
            float curv = (gSample.b - 0.5) * 2.0;
            float castShadow = gSample.a;

            // Natural seasonal snow resting on upward-facing ledges
            float snowAmt = 0.0;
            if (uSnowCover > 0.02) {
                float ledgeUp = smoothstep(0.26, 0.72, geomN.y);
                float noiseBreak = smoothstep(0.22, 0.78, rockLum + sin(vWorldPos.x * 1.9 + vWorldPos.y * 1.1) * 0.12);
                snowAmt = clamp(ledgeUp * uSnowCover * (0.55 + 0.65 * noiseBreak), 0.0, 0.92);
                baseRock = mix(baseRock, vec3(0.88, 0.92, 0.97), snowAmt);
            }

            vec3 L = normalize(uSunDir);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 H = normalize(L + V);

            float pocketAO = smoothstep(0.05, 0.58, rockLum) * 0.36 + 0.64;
            float overhangAO = smoothstep(-0.78, 0.44, geomN.y) * 0.46 + 0.54;
            float crackAO = clamp(0.88 + curv * 0.28, 0.60, 1.16);
            float ao = pocketAO * overhangAO * crackAO;

            float chalkAmt = clamp(chalk * 0.58, 0.0, 0.50) * (1.0 - localWet * 0.65) * (1.0 - snowAmt * 0.85);
            vec3 albedo = mix(baseRock, vec3(0.95, 0.94, 0.91), chalkAmt);

            if (uHeatmapAlpha > 0.005) {
                vec3 lowCol = vec3(0.72, 0.20, 0.18);
                vec3 midCol = vec3(0.88, 0.66, 0.22);
                vec3 highCol = vec3(0.16, 0.74, 0.46);
                vec3 heat = grip < 0.55
                    ? mix(lowCol, midCol, clamp((grip - 0.18) / 0.37, 0.0, 1.0))
                    : mix(midCol, highCol, clamp((grip - 0.55) / 0.35, 0.0, 1.0));
                albedo = mix(albedo, heat, uHeatmapAlpha * 0.58);
            }

            // Soft climber contact shadow on the rock face
            float dTorso = length((vWorldPos.xy - (uClimberTorso.xy + vec2(0.18, -0.16))) * vec2(1.0, 0.72));
            float dLH = length(vWorldPos.xy - (uClimberLH.xy + vec2(0.08, -0.07)));
            float dRH = length(vWorldPos.xy - (uClimberRH.xy + vec2(0.08, -0.07)));
            float shadow = smoothstep(0.18, 0.78, dTorso) * smoothstep(0.06, 0.28, dLH) * smoothstep(0.06, 0.28, dRH);
            float climberShadow = mix(0.54, 1.0, shadow);

            float totalSunShadow = climberShadow * castShadow;
            float rawNdotL = dot(N, L);
            float NdotL = max(rawNdotL, 0.0);
            float wrapDiff = clamp((rawNdotL + 0.08) / 1.08, 0.0, 1.0);
            vec3 hemiAmb = mix(uAmbLow, uAmbHigh, geomN.y * 0.5 + 0.5);

            // Crisp sunlit ledge catchlight for immediate 3D readability
            float ledgeMask = smoothstep(0.05, 0.42, geomN.y) * smoothstep(0.04, 0.36, curv + 0.18);
            vec3 edgeCatch = uSunColor * ledgeMask * 0.18 * totalSunShadow * uEnableRimSss;

            float specPow = mix(mix(20.0, 72.0, localWet), 48.0, snowAmt);
            float specStr = mix(mix(0.05, 0.42, localWet), 0.26, snowAmt);
            float spec = pow(max(dot(N, H), 1e-4), specPow) * specStr * NdotL * totalSunShadow;

            vec3 lit = albedo * (hemiAmb * ao + uSunColor * mix(NdotL, wrapDiff, 0.16) * 0.92 * totalSunShadow * ao + edgeCatch) + uSunColor * spec;

            if (uBrushActive > 0.5) {
                float dB = length(vWorldPos.xy - uBrushPos.xy);
                float ring = smoothstep(uBrushRadius - 0.045, uBrushRadius - 0.01, dB) *
                             (1.0 - smoothstep(uBrushRadius - 0.005, uBrushRadius + 0.025, dB));
                lit = mix(lit, uBrushColor, clamp(ring * 0.95 + (1.0 - smoothstep(0.0, uBrushRadius, dB)) * 0.15, 0.0, 0.92));
            }

            if (uAimActive > 0.5) {
                float dA = length(vWorldPos.xy - uAimPos.xy);
                float ring = smoothstep(0.13, 0.155, dA) * (1.0 - smoothstep(0.155, 0.185, dA));
                float dotC = 1.0 - smoothstep(0.02, 0.04, dA);
                vec3 aimCol = uAimGrip >= 0.72
                    ? vec3(0.22, 0.88, 0.54)
                    : (uAimGrip >= 0.48 ? vec3(0.96, 0.76, 0.24) : vec3(0.94, 0.32, 0.28));
                lit = mix(lit, aimCol, clamp(ring * 0.95 + dotC * 0.85, 0.0, 1.0));
            }

            float dist = length(uCamPos - vWorldPos);
            float fog = 1.0 - exp(-dist * dist * uFogDensity * uFogDensity * 2.2);
            vec3 finalColor = mix(lit, uFogColor, clamp(fog, 0.0, 0.65));
            finalColor = (finalColor * (2.51 * finalColor + 0.03)) / (finalColor * (2.43 * finalColor + 0.59) + 0.14);
            fragColor = vec4(clamp(finalColor, 0.0, 1.0), 1.0);
        }
    """

    // --- 2. Modern Lit Mesh Shader (Characters with Skin SSS & Cloth Weave/Folds, Hardware, Scenery) ---
    const val SOLID_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uMVP;
        uniform mat4 uModel;

        out vec3 vWorldPos;
        out vec3 vWorldNormal;
        out vec2 vUv;

        void main() {
            vec4 w = uModel * vec4(aPos, 1.0);
            vWorldPos = w.xyz;
            vWorldNormal = normalize(mat3(uModel) * aNormal);
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos, 1.0);
        }
    """

    const val SOLID_FRAGMENT = """#version 300 es
        precision mediump float;

        in vec3 vWorldPos;
        in vec3 vWorldNormal;
        in vec2 vUv;

        uniform vec3 uColor;
        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbLow;
        uniform vec3 uAmbHigh;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uRoughness;
        uniform float uAlpha;
        uniform sampler2D uTex;
        uniform float uUseTex;        // 0 = none, 1 = triplanar, 2 = mesh UV
        uniform float uTexScale;
        uniform float uTexStrength;
        uniform float uMaterialMode;  // 0 = standard, 1 = human skin SSS, 2 = cloth twill + joint fold shading, 3 = hair sheen
        uniform float uFoldPhase;
        uniform float uEnableRimSss;

        out vec4 fragColor;

        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(L + V);

            vec3 albedo = uColor;
            if (uUseTex > 0.5) {
                vec3 texCol;
                if (uUseTex > 1.5) {
                    texCol = texture(uTex, vUv * uTexScale).rgb;
                    if (uMaterialMode > 0.5) {
                        // Subtle multiplicative pore/weave texture tinted cleanly by character color!
                        albedo = mix(uColor, uColor * (0.72 + texCol * 0.58), uTexStrength);
                    } else {
                        albedo = mix(uColor, texCol, uTexStrength);
                    }
                } else {
                    vec3 an = abs(N);
                    vec2 uvProj = an.y > 0.65
                        ? vWorldPos.xz
                        : (an.x > 0.65 ? vWorldPos.zy : vWorldPos.xy);
                    texCol = texture(uTex, uvProj * uTexScale).rgb;
                    albedo = mix(uColor, uColor * (0.50 + texCol * 0.84), uTexStrength);
                }
            }

            float rawNdotL = dot(N, L);
            float NdotL = max(rawNdotL, 0.0);
            float wrapDiff = clamp((rawNdotL + 0.28) / 1.28, 0.0, 1.0);
            vec3 hemi = mix(uAmbLow, uAmbHigh, N.y * 0.5 + 0.5);

            vec3 sssTint = vec3(0.0);
            float foldShade = 1.0;
            float specPow = mix(92.0, 8.0, clamp(uRoughness, 0.0, 1.0));
            float specStr = mix(0.76, 0.03, clamp(uRoughness, 0.0, 1.0));
            float rimStr = mix(0.32, 0.09, clamp(uRoughness, 0.0, 1.0));

            if (uMaterialMode > 0.5 && uMaterialMode < 1.5 && uEnableRimSss > 0.5) {
                // Stylized-PBR human skin: warm peach subsurface scatter + soft healthy cheek/shoulder sheen
                float scatter = exp(-pow(abs(rawNdotL + 0.04) * 2.7, 2.0)) * 0.28;
                sssTint = vec3(0.95, 0.36, 0.22) * scatter * albedo;
                specPow = 24.0;
                specStr = 0.16;
                rimStr = 0.26;
            } else if (uMaterialMode >= 1.5 && uMaterialMode < 2.5) {
                // Stylized climbing apparel: soft organic vertical/diagonal drape folds (zero stripes!) + velvety rim
                float drape = sin(vUv.x * 16.0 + sin(vUv.y * 8.0) * 1.4 + uFoldPhase);
                foldShade = 0.90 + 0.10 * drape;
                float sheen = pow(max(1.0 - max(dot(N, V), 0.0), 1e-4), 2.8) * 0.15 * uEnableRimSss;
                sssTint = albedo * sheen;
                specPow = 12.0;
                specStr = 0.05;
                rimStr = 0.18;
            } else if (uMaterialMode >= 2.5) {
                // Stylized sculpted hair: dual-band anisotropic highlight + subtle depth toward roots
                foldShade = 0.86 + 0.14 * clamp(vUv.y, 0.0, 1.0);
                float hairBand = pow(max(dot(N, H), 1e-4), 44.0) * 0.44;
                float hairFill = pow(max(dot(N, normalize(V + vec3(0.0, 0.45, 0.15))), 1e-4), 18.0) * 0.16;
                sssTint = uSunColor * hairBand * 0.55 + uAmbHigh * hairFill;
                rimStr = 0.36;
            }

            float spec = pow(max(dot(N, H), 1e-4), specPow) * specStr * NdotL;
            float rim = pow(max(1.0 - max(dot(N, V), 0.0), 1e-4), 3.0) * rimStr * uEnableRimSss;

            vec3 col = albedo * foldShade * (hemi * 0.98 + uSunColor * mix(NdotL, wrapDiff, 0.32) * 0.84)
                + sssTint
                + uSunColor * spec
                + mix(uAmbHigh, uSunColor, 0.38) * rim;

            float dist = length(uCamPos - vWorldPos);
            float fog = 1.0 - exp(-dist * dist * uFogDensity * uFogDensity * 2.0);
            col = mix(col, uFogColor, clamp(fog, 0.0, 0.62));

            col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
            fragColor = vec4(clamp(col, 0.0, 1.0), uAlpha);
        }
    """

    // --- 3. Dynamic Seasonal Sky Dome ---
    const val SKY_VERTEX = """#version 300 es
        const vec2 VERTS[3] = vec2[3](
            vec2(-1.0, -1.0),
            vec2( 3.0, -1.0),
            vec2(-1.0,  3.0)
        );
        out vec2 vScreen;
        void main() {
            vec2 p = VERTS[gl_VertexID];
            vScreen = p * 0.5 + 0.5;
            gl_Position = vec4(p, 0.999, 1.0);
        }
    """

    const val SKY_FRAGMENT = """#version 300 es
        precision mediump float;
        in vec2 vScreen;
        uniform vec3 uSkyTop;
        uniform vec3 uSkyHorizon;
        uniform vec2 uSunScreenPos;
        uniform float uCloudCoverage;
        out vec4 fragColor;

        void main() {
            float y = clamp(vScreen.y, 0.0, 1.0);
            float x = vScreen.x;
            vec3 mid = mix(uSkyHorizon, uSkyTop, 0.45);
            vec3 sky = y > 0.48
                ? mix(mid, uSkyTop, (y - 0.48) / 0.52)
                : mix(uSkyHorizon, mid, y / 0.48);

            float sunDist = length(vScreen - uSunScreenPos);
            float horizonWarmth = exp(-(y - 0.22) * (y - 0.22) * 16.0) * (0.35 + 0.65 * clamp(x, 0.0, 1.0));
            sky += mix(vec3(0.08, 0.05, 0.02), uSkyHorizon * 0.15, 0.4) * horizonWarmth;

            // Layered seasonal cirrus + cumulus puffs
            float c1 = sin(x * 8.2 + sin(y * 16.0) * 0.65) * sin((y - 0.56) * 10.5);
            float c2 = sin(x * 15.0 - 1.7 + y * 5.0) * sin((y - 0.72) * 15.0);
            float cirrus = smoothstep(0.24 - uCloudCoverage * 0.20, 0.85, c1 * 0.62 + c2 * 0.44) * smoothstep(0.42, 0.62, y);
            vec3 cloudCol = mix(uSkyHorizon * 0.92, vec3(0.98, 0.98, 0.96), 0.65 - uCloudCoverage * 0.28);
            sky = mix(sky, cloudCol, cirrus * (0.18 + uCloudCoverage * 0.45));

            float puffA = exp(-dot((vScreen - vec2(0.21, 0.71)) * vec2(3.4, 8.4), (vScreen - vec2(0.21, 0.71)) * vec2(3.4, 8.4)))
                + 0.75 * exp(-dot((vScreen - vec2(0.31, 0.73)) * vec2(4.2, 9.4), (vScreen - vec2(0.31, 0.73)) * vec2(4.2, 9.4)));
            float puffB = exp(-dot((vScreen - vec2(0.60, 0.79)) * vec2(3.6, 9.2), (vScreen - vec2(0.60, 0.79)) * vec2(3.6, 9.2)))
                + 0.66 * exp(-dot((vScreen - vec2(0.69, 0.76)) * vec2(4.6, 10.8), (vScreen - vec2(0.69, 0.76)) * vec2(4.6, 10.8)));
            float cloudAlpha = smoothstep(0.55 - uCloudCoverage * 0.30, 0.95, max(puffA, puffB));
            sky = mix(sky, cloudCol, cloudAlpha * (0.28 + uCloudCoverage * 0.42));

            // Sun disc & glow attenuated by cloud coverage
            float sunVis = clamp(1.15 - uCloudCoverage * 0.75, 0.25, 1.0);
            sky += vec3(1.0, 0.93, 0.78) * exp(-sunDist * sunDist * 16.0) * 0.34 * sunVis;
            sky += vec3(1.0, 0.98, 0.90) * smoothstep(0.056, 0.015, sunDist) * 0.48 * sunVis;
            fragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
        }
    """

    // --- 4. Modern Animated Fresnel Water Shader (Coastal Sea & Ardèche Emerald River) ---
    const val WATER_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform float uTime;
        uniform float uWaveAmp;

        out vec3 vWorldPos;
        out vec2 vUv;

        void main() {
            vec4 world = uModel * vec4(aPos, 1.0);
            float w1 = sin(world.x * 1.15 + uTime * 1.85 + world.z * 0.42);
            float w2 = cos(world.z * 1.48 - uTime * 1.35 + world.x * 0.65);
            world.y += (w1 * 0.55 + w2 * 0.45) * uWaveAmp;
            vWorldPos = world.xyz;
            vUv = aUv;
            gl_Position = uMVP * vec4(aPos.x, aPos.y + (w1 * 0.55 + w2 * 0.45) * uWaveAmp * 0.35, aPos.z, 1.0);
        }
    """

    const val WATER_FRAGMENT = """#version 300 es
        precision mediump float;

        in vec3 vWorldPos;
        in vec2 vUv;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uSkyTop;
        uniform vec3 uSkyHorizon;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform vec3 uDeepColor;
        uniform vec3 uShallowColor;
        uniform float uTime;
        uniform float uFlowSpeed;
        uniform float uShoreZ;
        uniform float uHasArchShadow;
        uniform float uArchCenterX;

        out vec4 fragColor;

        float waveH(vec2 p, float t) {
            float a = sin(p.x * 1.65 + t * 1.40 + p.y * 0.72) * 0.45;
            float b = sin(p.y * 2.35 - t * 1.75 + p.x * 1.10) * 0.30;
            float c = cos((p.x + p.y * 0.8) * 4.20 + t * 2.55) * 0.16;
            float d = sin((p.x * 1.7 - p.y * 2.2) * 5.80 - t * 3.10) * 0.09;
            return a + b + c + d;
        }

        void main() {
            vec2 wp = vWorldPos.xz;
            float eps = 0.09;
            float flow = uTime * uFlowSpeed;
            vec2 pFlow = wp + vec2(flow * 0.65, flow * 0.22);

            float hC = waveH(pFlow, uTime);
            float hX = waveH(pFlow + vec2(eps, 0.0), uTime);
            float hZ = waveH(pFlow + vec2(0.0, eps), uTime);
            vec3 N = normalize(vec3((hC - hX) * 2.2, 1.0, (hC - hZ) * 2.2));

            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 R = reflect(-V, N);
            vec3 H = normalize(L + V);

            // Fresnel reflectivity (more mirror-like at grazing angles)
            float ndotv = clamp(dot(N, V), 0.0, 1.0);
            float fresnel = 0.05 + 0.90 * pow(1.0 - ndotv, 4.0);

            // Reflected sky gradient + soft green canyon bounce when inside gorge
            float skyT = clamp(R.y * 0.85 + 0.15, 0.0, 1.0);
            vec3 skyRefl = mix(uSkyHorizon, uSkyTop, skyT);
            if (uHasArchShadow > 0.5) {
                float gorgeBounce = smoothstep(0.0, 0.6, sin(R.x * 2.5 + 1.2) * 0.5 + 0.5) * 0.22;
                skyRefl = mix(skyRefl, vec3(0.24, 0.34, 0.19), gorgeBounce);
            }

            // Shallow-to-deep water absorption based on distance from shore/cliff wall
            float shoreDist = abs(vWorldPos.z - uShoreZ);
            float depthT = smoothstep(0.0, 5.2, shoreDist);
            vec3 waterBody = mix(uShallowColor, uDeepColor, depthT);

            // Subtle caustics shimmer in shallow zone
            float caustic = pow(clamp(0.5 + 0.5 * sin(pFlow.x * 6.5 + sin(pFlow.y * 5.2) * 2.0 + uTime * 2.1), 0.0, 1.0), 4.0);
            waterBody += uShallowColor * caustic * (1.0 - depthT) * 0.36;

            // Optional natural rock arch shadow cast onto the Ardèche river
            float archShade = 1.0;
            if (uHasArchShadow > 0.5) {
                float dx = abs(vWorldPos.x - uArchCenterX);
                float band = smoothstep(3.8, 0.4, abs(vWorldPos.z + 2.8)) * smoothstep(8.2, 2.5, dx);
                archShade = mix(1.0, 0.48, band);
            }

            vec3 col = mix(waterBody, skyRefl, clamp(fresnel * 0.88, 0.08, 0.90)) * archShade;

            // Crisp sun glitter sparkles across ripples
            float specBroad = pow(max(dot(N, H), 1e-4), 48.0) * 0.38;
            float specSharp = pow(max(dot(N, H), 1e-4), 220.0) * 1.45;
            col += uSunColor * (specBroad + specSharp) * archShade;

            // Animated translucent shoreline foam where water meets rock/beach
            float foamWave = sin(vWorldPos.x * 2.6 + uTime * 2.4) * 0.24 + cos(vWorldPos.x * 5.3 - uTime * 1.7) * 0.12;
            float foamBand = (1.0 - smoothstep(0.0, 0.72 + foamWave * 0.4, shoreDist));
            float foamEdge = smoothstep(0.18, 0.82, sin(vWorldPos.x * 9.0 + uTime * 1.9 + vWorldPos.z * 7.0) * 0.5 + 0.5);
            col = mix(col, vec3(0.92, 0.96, 0.98), clamp(foamBand * (0.48 + 0.38 * foamEdge), 0.0, 0.82));

            float dist = length(uCamPos - vWorldPos);
            float fog = 1.0 - exp(-dist * dist * uFogDensity * uFogDensity * 2.0);
            col = mix(col, uFogColor, clamp(fog, 0.0, 0.65));

            col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
            fragColor = vec4(clamp(col, 0.0, 1.0), 0.90);
        }
    """

    // --- 5. Alpha-Cutout Foliage & 2D Wildlife Card Shader ---
    const val SPRITE_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;

        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform float uTime;
        uniform float uWindAmt;

        out vec3 vWorldPos;
        out vec2 vUv;

        void main() {
            vec3 p = aPos;
            // Subtle wind sway strongest toward top/tip of foliage cards
            float sway = sin(uTime * 1.7 + uModel[3].x * 0.7 + uModel[3].y * 0.4) * uWindAmt * (1.0 - aUv.y);
            p.x += sway;
            p.z += sway * 0.45;
            vec4 world = uModel * vec4(p, 1.0);
            vWorldPos = world.xyz;
            vUv = aUv;
            gl_Position = uMVP * vec4(p, 1.0);
        }
    """

    const val SPRITE_FRAGMENT = """#version 300 es
        precision mediump float;

        in vec3 vWorldPos;
        in vec2 vUv;

        uniform sampler2D uSpriteTex;
        uniform vec3 uTint;
        uniform vec3 uSunColor;
        uniform vec3 uAmbLow;
        uniform vec3 uAmbHigh;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform vec3 uCamPos;
        uniform float uAlphaCutoff;

        out vec4 fragColor;

        void main() {
            vec4 s = texture(uSpriteTex, vUv);
            if (s.a < uAlphaCutoff) discard;
            vec3 hemi = mix(uAmbLow, uAmbHigh, clamp(1.0 - vUv.y * 0.65, 0.0, 1.0));
            vec3 light = hemi * 0.92 + uSunColor * 0.62;
            vec3 col = s.rgb * uTint * light;

            float dist = length(uCamPos - vWorldPos);
            float fog = 1.0 - exp(-dist * dist * uFogDensity * uFogDensity * 2.0);
            col = mix(col, uFogColor, clamp(fog, 0.0, 0.62));
            col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
            fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
        }
    """

    // --- 6. Continuous Skinned Stylized-PBR Character Shader (Pixar-Inspired) ---
    const val CHAR_SKINNED_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        layout(location = 2) in vec2 aUv;
        layout(location = 3) in vec4 aColorMat;     // rgb = vertex color/AO, a = matId (0=skin,1=cloth,2=hair,3=eye,4=metal/rubber,5=glass)
        layout(location = 4) in vec2 aBoneIds;      // b0, b1
        layout(location = 5) in vec2 aBoneWeights;  // w0, w1
        layout(location = 6) in vec3 aBlinkDelta;
        layout(location = 7) in vec3 aExprDelta;

        uniform mat4 uMVP;
        uniform mat4 uModel;
        uniform mat4 uBones[20];
        uniform float uBlinkWeight;
        uniform float uExprWeight;

        out vec3 vWorldPos;
        out vec3 vWorldNormal;
        out vec2 vUv;
        out vec4 vColorMat;

        void main() {
            int b0 = clamp(int(aBoneIds.x + 0.5), 0, 19);
            int b1 = clamp(int(aBoneIds.y + 0.5), 0, 19);
            float w0 = aBoneWeights.x;
            float w1 = aBoneWeights.y;
            mat4 skinM = uBones[b0] * w0 + uBones[b1] * w1;

            float blink = clamp(uBlinkWeight, 0.0, 1.0);
            float exprScale = uExprWeight >= 0.0 ? uExprWeight : (uExprWeight * 0.55);
            vec3 localPos = aPos + aBlinkDelta * blink + aExprDelta * exprScale;
            // Subtle corneal arc clearance mid-blink so upper eyelid glides smoothly over eyeball
            float blinkLen = length(aBlinkDelta);
            if (blinkLen > 1e-5) {
                float midBlink = 4.0 * blink * (1.0 - blink);
                localPos.z += blinkLen * midBlink * 0.16;
            }

            vec4 posed = skinM * vec4(localPos, 1.0);
            vec3 posedN = normalize(mat3(skinM) * aNormal);
            vec4 world = uModel * posed;
            vWorldPos = world.xyz;
            vWorldNormal = normalize(mat3(uModel) * posedN);
            vUv = aUv;
            vColorMat = aColorMat;
            gl_Position = uMVP * posed;
        }
    """

    const val CHAR_SKINNED_FRAGMENT = """#version 300 es
        precision mediump float;

        in vec3 vWorldPos;
        in vec3 vWorldNormal;
        in vec2 vUv;
        in vec4 vColorMat;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbLow;
        uniform vec3 uAmbHigh;
        uniform vec3 uFogColor;
        uniform float uFogDensity;
        uniform float uEnableRimSss;
        uniform float uAlpha;
        uniform vec2 uGazeOffset;
        uniform vec3 uIrisColor;
        uniform sampler2D uSkinTex;
        uniform sampler2D uClothTex;

        out vec4 fragColor;

        void main() {
            vec3 N = normalize(vWorldNormal);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 L = normalize(uSunDir);
            vec3 H = normalize(L + V);

            float matId = vColorMat.a;
            vec3 baseRgb = vColorMat.rgb;
            float rawNdotL = dot(N, L);
            float NdotL = max(rawNdotL, 0.0);
            float wrapDiff = clamp((rawNdotL + 0.34) / 1.34, 0.0, 1.0);
            vec3 hemi = mix(uAmbLow, uAmbHigh, N.y * 0.5 + 0.5);

            vec3 albedo = baseRgb;
            vec3 extraTint = vec3(0.0);
            float specPow = 24.0;
            float specStr = 0.14;
            float rimStr = 0.24;
            float outAlpha = uAlpha;

            if (matId < 0.5) {
                // 0: Stylized-PBR Human Skin with subtle pore micro-detail & warm peach subsurface wrap
                vec3 skinMicro = texture(uSkinTex, vUv * 4.5).rgb;
                albedo = mix(baseRgb, baseRgb * (0.86 + skinMicro * 0.28), 0.32);
                float scatter = exp(-pow(abs(rawNdotL + 0.06) * 2.5, 2.0)) * 0.30 * uEnableRimSss;
                extraTint = vec3(0.96, 0.35, 0.21) * scatter * albedo;
                specPow = 26.0;
                specStr = 0.15;
                rimStr = 0.26;
            } else if (matId < 1.5) {
                // 1: Clothing Textile Weave (matte organic woven fabric, zero striped artifacts)
                vec3 weave = texture(uClothTex, vUv * 6.0).rgb;
                albedo = mix(baseRgb, baseRgb * (0.84 + weave * 0.32), 0.38);
                float sheen = pow(max(1.0 - max(dot(N, V), 0.0), 0.0), 2.8) * 0.16 * uEnableRimSss;
                extraTint = albedo * sheen;
                specPow = 12.0;
                specStr = 0.05;
                rimStr = 0.18;
            } else if (matId < 2.5) {
                // 2: Sculpted Layered Hair with Kajiya-Kay-inspired dual anisotropic sheen
                float rootGrad = clamp(0.84 + vUv.y * 0.20, 0.78, 1.06);
                albedo = baseRgb * rootGrad;
                float strandWave = 0.94 + 0.06 * sin(vUv.x * 42.0);
                albedo *= strandWave;
                float hairBand1 = pow(max(dot(N, H), 1e-4), 48.0) * 0.42;
                float hairBand2 = pow(max(dot(N, normalize(V + vec3(0.0, 0.42, 0.16))), 1e-4), 20.0) * 0.16;
                extraTint = uSunColor * hairBand1 * 0.56 + uAmbHigh * hairBand2;
                specPow = 36.0;
                specStr = 0.20;
                rimStr = 0.34;
            } else if (matId < 3.5) {
                // 3: Procedural Pixar Eyeball (Sclera + Limbal Ring + Iris Fibers + Pupil + Studio Catchlight)
                vec2 eyeUv = vUv - uGazeOffset * 0.085;
                vec2 dVec = eyeUv - vec2(0.5, 0.5);
                float dist = length(dVec);
                float angle = atan(dVec.y, dVec.x);

                // Warm sclera base with soft socket AO near edge
                float socketAo = 1.0 - smoothstep(0.28, 0.48, dist) * 0.28;
                vec3 sclera = vec3(0.97, 0.96, 0.94) * socketAo;

                // Iris with subtle radial fibers & lower sunlit bounce
                float fiber = 0.88 + 0.12 * sin(angle * 22.0 + dist * 16.0);
                float lowerBounce = smoothstep(0.0, 0.18, -dVec.y) * 0.24;
                vec3 irisCol = uIrisColor * fiber * (0.90 + lowerBounce);
                // Dark limbal ring around iris edge
                float limbal = smoothstep(0.185, 0.228, dist) * (1.0 - smoothstep(0.228, 0.248, dist));
                irisCol = mix(irisCol, uIrisColor * 0.36, limbal * 0.85);

                float irisMask = 1.0 - smoothstep(0.225, 0.248, dist);
                float pupilMask = 1.0 - smoothstep(0.105, 0.124, dist);

                vec3 eyeCol = mix(sclera, irisCol, irisMask);
                eyeCol = mix(eyeCol, vec3(0.04, 0.04, 0.06), pupilMask);

                // Crisp Pixar glossy catchlights (upper-right primary + soft lower-left secondary)
                float catch1 = 1.0 - smoothstep(0.026, 0.042, length(eyeUv - vec2(0.562, 0.568)));
                float catch2 = 1.0 - smoothstep(0.012, 0.024, length(eyeUv - vec2(0.452, 0.454)));
                vec3 litEye = eyeCol * (hemi * 1.06 + uSunColor * mix(NdotL, wrapDiff, 0.45) * 0.78);
                litEye += vec3(1.0) * (catch1 * 0.95 + catch2 * 0.42);
                float corneaSpec = pow(max(dot(N, H), 1e-4), 120.0) * 0.72 * NdotL;
                litEye += uSunColor * corneaSpec;

                float fdist = length(uCamPos - vWorldPos);
                float fog = 1.0 - exp(-fdist * fdist * uFogDensity * uFogDensity * 2.0);
                litEye = mix(litEye, uFogColor, clamp(fog, 0.0, 0.55));
                litEye = (litEye * (2.51 * litEye + 0.03)) / (litEye * (2.43 * litEye + 0.59) + 0.14);
                fragColor = vec4(clamp(litEye, 0.0, 1.0), outAlpha);
                return;
            } else if (matId < 4.5) {
                // 4: Brushed Carabiner Metal / Shoe Rubber
                float isMetal = step(0.45, max(baseRgb.r, max(baseRgb.g, baseRgb.b)));
                specPow = mix(18.0, 78.0, isMetal);
                specStr = mix(0.14, 0.68, isMetal);
                rimStr = mix(0.16, 0.34, isMetal);
            } else {
                // 5: Eyeglasses Lens (semi-translucent tinted reflection)
                specPow = 96.0;
                specStr = 0.85;
                rimStr = 0.40;
                outAlpha = uAlpha * 0.62;
            }

            float spec = pow(max(dot(N, H), 1e-4), specPow) * specStr * NdotL;
            float rim = pow(max(1.0 - max(dot(N, V), 0.0), 1e-4), 3.0) * rimStr * uEnableRimSss;

            vec3 col = albedo * (hemi * 1.02 + uSunColor * mix(NdotL, wrapDiff, 0.34) * 0.84)
                + extraTint
                + uSunColor * spec
                + mix(uAmbHigh, uSunColor, 0.38) * rim;

            float dist = length(uCamPos - vWorldPos);
            float fog = 1.0 - exp(-dist * dist * uFogDensity * uFogDensity * 2.0);
            col = mix(col, uFogColor, clamp(fog, 0.0, 0.62));
            col = (col * (2.51 * col + 0.03)) / (col * (2.43 * col + 0.59) + 0.14);
            fragColor = vec4(clamp(col, 0.0, 1.0), outAlpha);
        }
    """

    fun linkProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val prog = GLES30.glCreateProgram()
        GLES30.glAttachShader(prog, vs)
        GLES30.glAttachShader(prog, fs)
        GLES30.glLinkProgram(prog)
        val status = IntArray(1)
        GLES30.glGetProgramiv(prog, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES30.glGetProgramInfoLog(prog)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return prog
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val status = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES30.glGetShaderInfoLog(s)}")
        }
        return s
    }
}
