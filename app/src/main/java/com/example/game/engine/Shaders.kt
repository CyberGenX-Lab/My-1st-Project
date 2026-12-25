package com.example.game.engine

object Shaders {
    const val WORLD_VERTEX = """
        uniform mat4 uMvpMatrix;
        uniform mat4 uModelMatrix;
        uniform mat3 uNormalMatrix;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;

        void main() {
            vec4 worldPos = uModelMatrix * vec4(aPosition, 1.0);
            vWorldPos = worldPos.xyz;
            vNormal = normalize(uNormalMatrix * aNormal);
            vColor = aColor;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val WORLD_FRAGMENT = """
        precision mediump float;
        varying vec3 vWorldPos;
        varying vec3 vNormal;
        varying vec4 vColor;

        uniform vec3 uSunDir;
        uniform vec3 uSunColor;
        uniform vec3 uAmbientSky;
        uniform vec3 uAmbientGround;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform vec3 uCamPos;
        uniform float uNightFactor;
        uniform vec3 uHeadlightPos;
        uniform vec3 uHeadlightDir;
        uniform float uHeadlightOn;

        void main() {
            vec3 n = normalize(vNormal);
            // Alpha channel encodes emissive strength: alpha > 0.99 means normal lit;
            // alpha in (0.0..0.95) means special emissive tag: use (1.0 - alpha) scaled by nightFactor
            // For crisp simplicity we pass emissive flag via color alpha >= 0.95 normal, < 0.0 not used.
            float isEmissive = step(vColor.a, 0.92);
            vec3 baseColor = vColor.rgb;

            // Sun directional diffuse
            float ndl = max(dot(n, normalize(uSunDir)), 0.0);
            // Hemisphere ambient bounce
            float hemi = n.y * 0.5 + 0.5;
            vec3 ambient = mix(uAmbientGround, uAmbientSky, hemi);

            vec3 lit = baseColor * (ambient + uSunColor * ndl);

            // Soft specular rim
            vec3 viewDir = normalize(uCamPos - vWorldPos);
            vec3 halfVec = normalize(normalize(uSunDir) + viewDir);
            float spec = pow(max(dot(n, halfVec), 0.0), 20.0) * ndl * (1.0 - uNightFactor) * 0.22;
            lit += uSunColor * spec;

            // Vehicle headlight cone illumination on roads & buildings
            if (uHeadlightOn > 0.5) {
                vec3 toFrag = vWorldPos - uHeadlightPos;
                float dist = length(toFrag);
                if (dist > 0.5 && dist < 44.0) {
                    vec3 dir = toFrag / dist;
                    float cone = dot(dir, normalize(uHeadlightDir));
                    float spot = smoothstep(0.62, 0.93, cone);
                    float atten = 1.0 - clamp(dist / 44.0, 0.0, 1.0);
                    float bounce = max(dot(n, -dir), 0.25);
                    lit += baseColor * vec3(1.0, 0.93, 0.68) * spot * atten * atten * bounce * (0.45 + 1.35 * uNightFactor);
                }
            }

            // Emissive glow for windows, streetlamps, headlights, beacons
            if (isEmissive > 0.5) {
                float glowBoost = mix(0.65, 1.85, uNightFactor);
                if (vColor.a < 0.65) {
                    // Always-bright beacon / neon / headlights
                    glowBoost = 1.35;
                }
                lit = baseColor * glowBoost;
            }

            // Distance atmospheric fog
            float camDist = length(uCamPos - vWorldPos);
            float fogFactor = clamp((camDist - uFogStart) / (uFogEnd - uFogStart), 0.0, 1.0);
            vec3 finalColor = mix(lit, uFogColor, fogFactor * fogFactor);

            gl_FragColor = vec4(finalColor, 1.0);
        }
    """

    const val UNLIT_VERTEX = """
        uniform mat4 uMvpMatrix;
        attribute vec3 aPosition;
        attribute vec4 aColor;
        varying vec4 vColor;
        void main() {
            vColor = aColor;
            gl_Position = uMvpMatrix * vec4(aPosition, 1.0);
        }
    """

    const val UNLIT_FRAGMENT = """
        precision mediump float;
        varying vec4 vColor;
        void main() {
            gl_FragColor = vColor;
        }
    """
}
