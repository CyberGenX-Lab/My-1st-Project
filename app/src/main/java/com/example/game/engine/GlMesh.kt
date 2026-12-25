package com.example.game.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.cos
import kotlin.math.sin

class GlMesh(private val data: FloatArray, private val vertexCount: Int) {
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }

    fun draw(posHandle: Int, normHandle: Int, colorHandle: Int) {
        val stride = FLOATS_PER_VERTEX * 4
        buffer.position(0)
        GLES20.glVertexAttribPointer(posHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(posHandle)

        if (normHandle >= 0) {
            buffer.position(3)
            GLES20.glVertexAttribPointer(normHandle, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(normHandle)
        }

        buffer.position(6)
        GLES20.glVertexAttribPointer(colorHandle, 4, GLES20.GL_FLOAT, false, stride, buffer)
        GLES20.glEnableVertexAttribArray(colorHandle)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    companion object {
        const val FLOATS_PER_VERTEX = 10 // x, y, z, nx, ny, nz, r, g, b, a
    }
}

/**
 * Lightweight geometry builder emitting flat-shaded or smooth-shaded triangles
 * into a single batched FloatArray for ultra-fast single-draw-call rendering.
 */
class MeshBuilder(initialCapacityFloats: Int = 6000) {
    private var arr = FloatArray(initialCapacityFloats)
    private var count = 0

    private fun ensure(extra: Int) {
        if (count + extra > arr.size) {
            val next = maxOf(arr.size * 2, count + extra + 1024)
            arr = arr.copyOf(next)
        }
    }

    fun vertex(
        x: Float, y: Float, z: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        ensure(10)
        arr[count++] = x
        arr[count++] = y
        arr[count++] = z
        arr[count++] = nx
        arr[count++] = ny
        arr[count++] = nz
        arr[count++] = r
        arr[count++] = g
        arr[count++] = b
        arr[count++] = a
    }

    fun quad(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        x4: Float, y4: Float, z4: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a)

        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a)
        vertex(x4, y4, z4, nx, ny, nz, r, g, b, a)
    }

    fun tri(
        x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float,
        x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        vertex(x1, y1, z1, nx, ny, nz, r, g, b, a)
        vertex(x2, y2, z2, nx, ny, nz, r, g, b, a)
        vertex(x3, y3, z3, nx, ny, nz, r, g, b, a)
    }

    /** Axis-aligned box centered at (cx, cy, cz) with full size (sx, sy, sz). */
    fun box(
        cx: Float, cy: Float, cz: Float,
        sx: Float, sy: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val x0 = cx - hx; val x1 = cx + hx
        val y0 = cy - hy; val y1 = cy + hy
        val z0 = cz - hz; val z1 = cz + hz

        // Subtle face tinting for rich crisp depth
        val sideMul = 0.90f
        val backMul = 0.80f
        val botMul = 0.70f

        // +Y top
        quad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0f, 1f, 0f, r, g, b, a)
        // -Y bottom
        quad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0f, -1f, 0f, r * botMul, g * botMul, b * botMul, a)
        // +Z front
        quad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0f, 0f, 1f, r * sideMul, g * sideMul, b * sideMul, a)
        // -Z back
        quad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0f, 0f, -1f, r * backMul, g * backMul, b * backMul, a)
        // +X right
        quad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1f, 0f, 0f, r * sideMul, g * sideMul, b * sideMul, a)
        // -X left
        quad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1f, 0f, 0f, r * backMul, g * backMul, b * backMul, a)
    }

    /** Flat horizontal slab facing upward at y. */
    fun flatPlane(
        cx: Float, y: Float, cz: Float,
        sx: Float, sz: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        quad(cx - hx, y, cz + hz, cx + hx, y, cz + hz, cx + hx, y, cz - hz, cx - hx, y, cz - hz, 0f, 1f, 0f, r, g, b, a)
    }

    /** Vertical cylinder or tapered cone-frustum along Y axis. */
    fun cylinderY(
        cx: Float, yBottom: Float, cz: Float,
        radiusBottom: Float, radiusTop: Float,
        height: Float, segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        val yTop = yBottom + height
        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val nx = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            quad(
                cx + c0 * radiusBottom, yBottom, cz + s0 * radiusBottom,
                cx + c1 * radiusBottom, yBottom, cz + s1 * radiusBottom,
                cx + c1 * radiusTop, yTop, cz + s1 * radiusTop,
                cx + c0 * radiusTop, yTop, cz + s0 * radiusTop,
                nx, 0.15f, nz, r, g, b, a,
            )
            if (radiusTop > 0.02f) {
                tri(
                    cx, yTop, cz,
                    cx + c0 * radiusTop, yTop, cz + s0 * radiusTop,
                    cx + c1 * radiusTop, yTop, cz + s1 * radiusTop,
                    0f, 1f, 0f, r, g, b, a,
                )
            }
        }
    }

    /** Wheel cylinder aligned along X axis (rolls around X). */
    fun wheelX(
        cx: Float, cy: Float, cz: Float,
        radius: Float, width: Float, segments: Int,
        tireR: Float, tireG: Float, tireB: Float,
        rimR: Float, rimG: Float, rimB: Float,
    ) {
        val hx = width * 0.5f
        val step = (Math.PI * 2.0 / segments).toFloat()
        for (i in 0 until segments) {
            val a0 = i * step
            val a1 = (i + 1) * step
            val c0 = cos(a0); val s0 = sin(a0)
            val c1 = cos(a1); val s1 = sin(a1)
            val ny = cos((a0 + a1) * 0.5f)
            val nz = sin((a0 + a1) * 0.5f)
            // Tire tread
            quad(
                cx - hx, cy + c0 * radius, cz + s0 * radius,
                cx + hx, cy + c0 * radius, cz + s0 * radius,
                cx + hx, cy + c1 * radius, cz + s1 * radius,
                cx - hx, cy + c1 * radius, cz + s1 * radius,
                0f, ny, nz, tireR, tireG, tireB, 1f,
            )
            // Outer rim caps
            val rimRad = radius * 0.58f
            tri(cx + hx, cy, cz, cx + hx, cy + c0 * radius, cz + s0 * radius, cx + hx, cy + c1 * radius, cz + s1 * radius, 1f, 0f, 0f, tireR, tireG, tireB, 1f)
            tri(cx - hx, cy, cz, cx - hx, cy + c1 * radius, cz + s1 * radius, cx - hx, cy + c0 * radius, cz + s0 * radius, -1f, 0f, 0f, tireR, tireG, tireB, 1f)
            tri(cx + hx + 0.01f, cy, cz, cx + hx + 0.01f, cy + c0 * rimRad, cz + s0 * rimRad, cx + hx + 0.01f, cy + c1 * rimRad, cz + s1 * rimRad, 1f, 0f, 0f, rimR, rimG, rimB, 1f)
            tri(cx - hx - 0.01f, cy, cz, cx - hx - 0.01f, cy + c1 * rimRad, cz + s1 * rimRad, cx - hx - 0.01f, cy + c0 * rimRad, cz + s0 * rimRad, -1f, 0f, 0f, rimR, rimG, rimB, 1f)
        }
    }

    /** Stylized dome / hemisphere for mosques, shrines, Mazar-e-Quaid. */
    fun dome(
        cx: Float, cy: Float, cz: Float,
        radius: Float, heightScale: Float,
        rings: Int, segments: Int,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        val segStep = (Math.PI * 2.0 / segments).toFloat()
        for (ring in 0 until rings) {
            val phi0 = (ring.toFloat() / rings) * (Math.PI.toFloat() * 0.5f)
            val phi1 = ((ring + 1).toFloat() / rings) * (Math.PI.toFloat() * 0.5f)
            val r0 = cos(phi0) * radius
            val y0 = cy + sin(phi0) * radius * heightScale
            val r1 = cos(phi1) * radius
            val y1 = cy + sin(phi1) * radius * heightScale
            for (s in 0 until segments) {
                val t0 = s * segStep
                val t1 = (s + 1) * segStep
                val nx = cos((t0 + t1) * 0.5f) * cos((phi0 + phi1) * 0.5f)
                val ny = sin((phi0 + phi1) * 0.5f)
                val nz = sin((t0 + t1) * 0.5f) * cos((phi0 + phi1) * 0.5f)
                quad(
                    cx + cos(t0) * r0, y0, cz + sin(t0) * r0,
                    cx + cos(t1) * r0, y0, cz + sin(t1) * r0,
                    cx + cos(t1) * r1, y1, cz + sin(t1) * r1,
                    cx + cos(t0) * r1, y1, cz + sin(t0) * r1,
                    nx, ny, nz, r, g, b, a,
                )
            }
        }
    }

    /** Pyramid / tent roof (great for Faisal Mosque, mountains, palm fronds). */
    fun pyramid(
        cx: Float, yBase: Float, cz: Float,
        baseX: Float, baseZ: Float, height: Float,
        r: Float, g: Float, b: Float, a: Float = 1f,
    ) {
        val hx = baseX * 0.5f
        val hz = baseZ * 0.5f
        val ty = yBase + height
        tri(cx - hx, yBase, cz + hz, cx + hx, yBase, cz + hz, cx, ty, cz, 0f, 0.55f, 0.8f, r, g, b, a)
        tri(cx + hx, yBase, cz + hz, cx + hx, yBase, cz - hz, cx, ty, cz, 0.8f, 0.55f, 0f, r * 0.92f, g * 0.92f, b * 0.92f, a)
        tri(cx + hx, yBase, cz - hz, cx - hx, yBase, cz - hz, cx, ty, cz, 0f, 0.55f, -0.8f, r * 0.84f, g * 0.84f, b * 0.84f, a)
        tri(cx - hx, yBase, cz - hz, cx - hx, yBase, cz + hz, cx, ty, cz, -0.8f, 0.55f, 0f, r * 0.88f, g * 0.88f, b * 0.88f, a)
    }

    fun build(): GlMesh {
        val trimmed = arr.copyOf(count)
        return GlMesh(trimmed, count / GlMesh.FLOATS_PER_VERTEX)
    }
}
