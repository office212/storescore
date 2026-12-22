/* Block codec of the .ssp sound packs. The player's decoder is engine/.../synth/PackCodec.kt; both do the same float
 * operations in the same order, so what is measured here is what the app plays.
 * A block holds 256 frames of one channel: order byte, step byte, four 4-bit widths, order x int16 (Q12) predictor, residuals.
 * Build: cc -O2 -ffp-contract=off -shared -fPIC -o codec.so codec.c -lm */
#include <math.h>
#include <stdint.h>
#include <string.h>
#include <stdlib.h>
#define N 256
#define SUB 64
#define KEY 16
#define MAXO 16

static float step_of(int e) { return (float)exp2(e / 4.0 - 6.0); }

static void lpc(const float *x, int have, int order, double *out) {
    /* x points at the block; `have` samples before it may be looked at. Windowed autocorrelation, Levinson. */
    double w[N + 256], r[MAXO + 1]; int pre = have < 128 ? have : 128; int n = N + pre;
    for (int i = 0; i < n; i++) { double t = (i + 0.5) / n; w[i] = x[i - pre] * sin(M_PI * t); }
    for (int k = 0; k <= order; k++) { double s = 0; for (int i = k; i < n; i++) s += w[i] * w[i - k]; r[k] = s; }
    r[0] = r[0] * 1.0000001 + 1e-9;
    double a[MAXO + 1] = {0}, e = r[0];
    for (int i = 1; i <= order; i++) {
        double k = r[i]; for (int j = 1; j < i; j++) k -= a[j] * r[i - j];
        k /= e; double b[MAXO + 1]; memcpy(b, a, sizeof b);
        for (int j = 1; j < i; j++) a[j] = b[j] - k * b[i - j];
        a[i] = k; e *= 1 - k * k; if (e <= 0) break;
    }
    for (int i = 0; i < order; i++) out[i] = a[i + 1];
}

/* Encodes one block; h = 16 last decoded samples (h[15] newest), updated. Returns bytes, or -1 when the residual does not fit. */
static int block(const float *x, int n, int order, const int16_t *q12, int e, float *h, uint8_t *out) {
    float c[MAXO], st = step_of(e), buf[MAXO + N]; int q[N];
    for (int i = 0; i < order; i++) c[i] = q12[i] * (1.0f / 4096.0f);
    memcpy(buf, h, MAXO * sizeof(float));
    for (int i = 0; i < N; i++) {
        float p = 0.0f; const float *y = buf + MAXO + i;
        for (int k = 0; k < order; k++) p += c[k] * y[-1 - k];
        float want = i < n ? x[i] : p;
        long v = lrintf((want - p) / st);
        if (v > 32767 || v < -32768) return -1;
        q[i] = (int)v; buf[MAXO + i] = p + (float)q[i] * st;
    }
    int width[4]; int bits = 0;
    for (int s = 0; s < 4; s++) {
        int m = 0;
        for (int i = s * SUB; i < (s + 1) * SUB; i++) { int a = q[i] < 0 ? -q[i] - 1 : q[i]; int w = q[i] == 0 ? 0 : 1; while (a) { w++; a >>= 1; } if (w > m) m = w; }
        if (m > 15) return -1;
        width[s] = m; bits += m * SUB;
    }
    out[0] = order; out[1] = e; out[2] = width[0] | width[1] << 4; out[3] = width[2] | width[3] << 4;
    int o = 4; for (int i = 0; i < order; i++) { out[o++] = q12[i] & 255; out[o++] = (q12[i] >> 8) & 255; }
    uint64_t acc = 0; int fill = 0;
    for (int i = 0; i < N; i++) {
        int w = width[i / SUB]; if (!w) continue;
        acc |= (uint64_t)(q[i] & ((1 << w) - 1)) << fill; fill += w;
        while (fill >= 8) { out[o++] = acc & 255; acc >>= 8; fill -= 8; }
    }
    if (fill) out[o++] = acc & 255;
    memcpy(h, buf + N, MAXO * sizeof(float));
    return o;
}

/* x: ch x n samples (channel after channel), steps: ch x blocks step exponents. index: byte offset of each key block. Returns bytes. */
int64_t encode(const float *x, int64_t n, int ch, const uint8_t *steps, uint8_t *out, uint32_t *index) {
    static const int ORD[] = {0, 1, 2, 4, 8, 12, 16};
    int64_t blocks = (n + N - 1) / N, o = 0; float hist[2][MAXO];
    for (int64_t b = 0; b < blocks; b++) {
        if (b % KEY == 0) { index[b / KEY] = (uint32_t)o; memset(hist, 0, sizeof hist); }
        int m = n - b * N < N ? (int)(n - b * N) : N;
        for (int c = 0; c < ch; c++) {
            float pad[N + 256]; const float *src = x + c * n + b * N; int have = b * N < 128 ? (int)(b * N) : 128;
            memset(pad, 0, sizeof pad); memcpy(pad + 128 - have, src - have, (have + m) * sizeof(float));
            uint8_t best[1024], tmp[1024]; int bl = -1, e = steps[c * blocks + b]; float bh[MAXO];
            for (; bl < 0 && e < 100; e += 2) for (unsigned i = 0; i < sizeof ORD / sizeof *ORD; i++) {
                int16_t q[MAXO]; double a[MAXO]; int ok = 1, od = ORD[i];
                if (od) { lpc(pad + 128, have, od, a); for (int k = 0; k < od; k++) { double v = a[k] * 4096; if (fabs(v) > 32000) ok = 0; else q[k] = (int16_t)lrint(v); } }
                if (!ok) continue;
                float h[MAXO]; memcpy(h, hist[c], sizeof h);
                int l = block(pad + 128, m, od, q, e, h, tmp);
                /* Longer predictors cost time on the phone, so they have to earn it. */
                if (l > 0 && (bl < 0 || l + od / 2 < bl + best[0] / 2)) { bl = l; memcpy(best, tmp, l); memcpy(bh, h, sizeof h); }
            }
            if (bl < 0) return -1;
            memcpy(out + o, best, bl); memcpy(hist[c], bh, sizeof bh); o += bl;
        }
    }
    return o;
}

int64_t decode(const uint8_t *in, int64_t n, int ch, float *x) {
    int64_t blocks = (n + N - 1) / N, o = 0; float hist[2][MAXO];
    for (int64_t b = 0; b < blocks; b++) {
        if (b % KEY == 0) memset(hist, 0, sizeof hist);
        for (int c = 0; c < ch; c++) {
            int od = in[o]; float st = step_of(in[o + 1]); int w[4] = {in[o + 2] & 15, in[o + 2] >> 4, in[o + 3] & 15, in[o + 3] >> 4}; o += 4;
            float co[MAXO], buf[MAXO + N]; memcpy(buf, hist[c], sizeof hist[c]);
            for (int i = 0; i < od; i++, o += 2) co[i] = (int16_t)(in[o] | in[o + 1] << 8) * (1.0f / 4096.0f);
            uint64_t acc = 0; int fill = 0;
            for (int i = 0; i < N; i++) {
                int wd = w[i / SUB], v = 0;
                if (wd) { while (fill < wd) { acc |= (uint64_t)in[o++] << fill; fill += 8; } v = (int)(acc & ((1u << wd) - 1)); if (v >> (wd - 1)) v -= 1 << wd; acc >>= wd; fill -= wd; }
                float p = 0.0f; for (int k = 0; k < od; k++) p += co[k] * buf[MAXO + i - 1 - k];
                buf[MAXO + i] = p + (float)v * st;
                if (b * N + i < n) x[c * n + b * N + i] = buf[MAXO + i];
            }
            memcpy(hist[c], buf + N, sizeof hist[c]);
        }
    }
    return o;
}
