#include <android/log.h>
#include <jni.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cmath>
#include <cstdint>
#include <cstring>
#include <fstream>
#include <vector>

#include "webp/decode.h"
#include "webp/demux.h"
#include "webp/encode.h"
#include "webp/mux.h"

namespace {

constexpr char kTag[] = "YolkerWebP";
constexpr int kTargetSize = 512;
constexpr size_t kMaxAnimatedBytes = 500 * 1024;
constexpr size_t kMaxStaticBytes = 100 * 1024;
constexpr int kMinFrameDurationMs = 8;

constexpr int kStatusAlreadyOk = 0;
constexpr int kStatusNormalized = 1;
constexpr int kStatusOverBudget = 2;
constexpr int kStatusCancelled = 3;
constexpr int kStatusError = -1;

// Monotonic token so a new preview cancels stale unawaited pre-warms between frames.
std::atomic<int64_t> g_cancel_generation{0};

struct DecodedFrame {
    std::vector<uint8_t> rgba;  // 512x512 RGBA centered on transparent canvas.
    int duration_ms = 100;
};

bool IsCancelled(int64_t token) {
    return token > 0 && token < g_cancel_generation.load(std::memory_order_relaxed);
}

bool ReadFileBytes(const char* path, std::vector<uint8_t>* out) {
    std::ifstream file(path, std::ios::binary | std::ios::ate);
    if (!file.is_open()) return false;
    const auto size = file.tellg();
    if (size <= 0) return false;
    out->resize(static_cast<size_t>(size));
    file.seekg(0, std::ios::beg);
    return static_cast<bool>(file.read(reinterpret_cast<char*>(out->data()), size));
}

bool WriteFileBytes(const char* path, const uint8_t* data, size_t size) {
    std::ofstream file(path, std::ios::binary | std::ios::trunc);
    if (!file.is_open()) return false;
    file.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(size));
    return file.good();
}

// Fast integer fixed-point premultiplied-alpha bilinear fit-inside into a transparent 512x512 canvas.
std::vector<uint8_t> FitContainTo512(const uint8_t* src, int src_w, int src_h) {
    constexpr size_t kOutBytes = kTargetSize * kTargetSize * 4;
    if (src_w == kTargetSize && src_h == kTargetSize) {
        return std::vector<uint8_t>(src, src + kOutBytes);
    }

    std::vector<uint8_t> dst(kOutBytes, 0);
    const float scale = std::min(
        static_cast<float>(kTargetSize) / src_w,
        static_cast<float>(kTargetSize) / src_h
    );
    const int dst_w = std::clamp(static_cast<int>(src_w * scale + 0.5f), 1, kTargetSize);
    const int dst_h = std::clamp(static_cast<int>(src_h * scale + 0.5f), 1, kTargetSize);
    const int offset_x = (kTargetSize - dst_w) / 2;
    const int offset_y = (kTargetSize - dst_h) / 2;

    // Precompute X coordinates & 8-bit weights once (reused for every row).
    std::vector<int> x0_lut(dst_w);
    std::vector<int> x1_lut(dst_w);
    std::vector<int> wx_lut(dst_w);
    for (int x = 0; x < dst_w; ++x) {
        const int sx_fp = ((x * 2 + 1) * src_w * 128) / dst_w - 128;
        const int x0 = std::clamp(sx_fp >> 8, 0, src_w - 1);
        x0_lut[x] = x0 * 4;
        x1_lut[x] = std::min(x0 + 1, src_w - 1) * 4;
        wx_lut[x] = std::clamp(sx_fp - (x0 << 8), 0, 256);
    }

    for (int y = 0; y < dst_h; ++y) {
        const int sy_fp = ((y * 2 + 1) * src_h * 128) / dst_h - 128;
        const int y0 = std::clamp(sy_fp >> 8, 0, src_h - 1);
        const int y1 = std::min(y0 + 1, src_h - 1);
        const int wy = std::clamp(sy_fp - (y0 << 8), 0, 256);
        const int iwy = 256 - wy;

        const uint8_t* row0 = src + y0 * src_w * 4;
        const uint8_t* row1 = src + y1 * src_w * 4;
        uint8_t* out_row = dst.data() + ((y + offset_y) * kTargetSize + offset_x) * 4;

        for (int x = 0; x < dst_w; ++x) {
            const int ix0 = x0_lut[x];
            const int ix1 = x1_lut[x];
            const int wx = wx_lut[x];
            const int iwx = 256 - wx;

            const uint32_t w00 = static_cast<uint32_t>(iwx * iwy);
            const uint32_t w10 = static_cast<uint32_t>(wx * iwy);
            const uint32_t w01 = static_cast<uint32_t>(iwx * wy);
            const uint32_t w11 = static_cast<uint32_t>(wx * wy);

            const uint8_t* p00 = row0 + ix0;
            const uint8_t* p10 = row0 + ix1;
            const uint8_t* p01 = row1 + ix0;
            const uint8_t* p11 = row1 + ix1;

            const uint32_t wa00 = w00 * p00[3];
            const uint32_t wa10 = w10 * p10[3];
            const uint32_t wa01 = w01 * p01[3];
            const uint32_t wa11 = w11 * p11[3];
            const uint32_t sum_wa = wa00 + wa10 + wa01 + wa11;

            uint8_t* out = out_row + x * 4;
            if (sum_wa == 0) continue;

            // Fast path: fully opaque neighborhood avoids division.
            if (sum_wa == (1u << 16) * 255u) {
                out[0] = static_cast<uint8_t>((w00 * p00[0] + w10 * p10[0] + w01 * p01[0] + w11 * p11[0] + 32768u) >> 16);
                out[1] = static_cast<uint8_t>((w00 * p00[1] + w10 * p10[1] + w01 * p01[1] + w11 * p11[1] + 32768u) >> 16);
                out[2] = static_cast<uint8_t>((w00 * p00[2] + w10 * p10[2] + w01 * p01[2] + w11 * p11[2] + 32768u) >> 16);
                out[3] = 255;
            } else {
                const uint32_t half = sum_wa / 2;
                out[0] = static_cast<uint8_t>((wa00 * p00[0] + wa10 * p10[0] + wa01 * p01[0] + wa11 * p11[0] + half) / sum_wa);
                out[1] = static_cast<uint8_t>((wa00 * p00[1] + wa10 * p10[1] + wa01 * p01[1] + wa11 * p11[1] + half) / sum_wa);
                out[2] = static_cast<uint8_t>((wa00 * p00[2] + wa10 * p10[2] + wa01 * p01[2] + wa11 * p11[2] + half) / sum_wa);
                out[3] = static_cast<uint8_t>((sum_wa + 32768u) >> 16);
            }
        }
    }
    return dst;
}

float EstimateInitialAnimQuality(size_t frame_count) {
    const size_t bytes_per_frame = kMaxAnimatedBytes / std::max<size_t>(frame_count, 1);
    if (bytes_per_frame >= 28 * 1024) return 72.f;
    if (bytes_per_frame >= 16 * 1024) return 55.f;
    if (bytes_per_frame >= 10 * 1024) return 42.f;
    return 30.f;
}

bool EncodeAnimated(
    const std::vector<DecodedFrame>& frames,
    float quality,
    int loop_count,
    int64_t cancel_token,
    std::vector<uint8_t>* out_bytes,
    bool* was_cancelled
) {
    WebPAnimEncoderOptions enc_options;
    if (!WebPAnimEncoderOptionsInit(&enc_options)) return false;
    enc_options.anim_params.loop_count = loop_count;
    // Turbo mode: disable dual lossy+lossless trial per frame (~2x speedup).
    enc_options.allow_mixed = 0;
    enc_options.minimize_size = 0;

    WebPAnimEncoder* enc = WebPAnimEncoderNew(kTargetSize, kTargetSize, &enc_options);
    if (enc == nullptr) return false;

    WebPConfig config;
    if (!WebPConfigInit(&config) || !WebPConfigPreset(&config, WEBP_PRESET_DEFAULT, quality)) {
        WebPAnimEncoderDelete(enc);
        return false;
    }
    config.quality = quality;
    config.method = 0;        // Fastest encoder method (~3-5x faster than method 3).
    config.thread_level = 1;  // Use multi-threading across cores.
    config.pass = 1;
    config.lossless = 0;

    WebPPicture pic;
    if (!WebPPictureInit(&pic)) {
        WebPAnimEncoderDelete(enc);
        return false;
    }
    pic.use_argb = 1;
    pic.width = kTargetSize;
    pic.height = kTargetSize;

    int timestamp_ms = 0;
    bool ok = true;
    for (const auto& frame : frames) {
        if (IsCancelled(cancel_token)) {
            *was_cancelled = true;
            ok = false;
            break;
        }
        if (!WebPPictureImportRGBA(&pic, frame.rgba.data(), kTargetSize * 4)) {
            ok = false;
            break;
        }
        if (!WebPAnimEncoderAdd(enc, &pic, timestamp_ms, &config)) {
            ok = false;
            break;
        }
        WebPPictureFree(&pic);
        if (!WebPPictureInit(&pic)) {
            ok = false;
            break;
        }
        pic.use_argb = 1;
        pic.width = kTargetSize;
        pic.height = kTargetSize;
        timestamp_ms += frame.duration_ms;
    }
    WebPPictureFree(&pic);

    if (ok && !WebPAnimEncoderAdd(enc, nullptr, timestamp_ms, nullptr)) {
        ok = false;
    }

    WebPData webp_data;
    WebPDataInit(&webp_data);
    if (ok && WebPAnimEncoderAssemble(enc, &webp_data)) {
        out_bytes->assign(webp_data.bytes, webp_data.bytes + webp_data.size);
    } else {
        ok = false;
    }
    WebPDataClear(&webp_data);
    WebPAnimEncoderDelete(enc);
    return ok && !out_bytes->empty();
}

std::vector<DecodedFrame> DropEverySecondFrame(const std::vector<DecodedFrame>& src) {
    std::vector<DecodedFrame> out;
    out.reserve((src.size() + 1) / 2);
    for (size_t i = 0; i < src.size(); i += 2) {
        DecodedFrame kept = src[i];
        if (i + 1 < src.size()) {
            kept.duration_ms += src[i + 1].duration_ms;
        }
        out.push_back(std::move(kept));
    }
    return out;
}

bool EncodeStatic(const std::vector<uint8_t>& rgba, float quality, std::vector<uint8_t>* out_bytes) {
    WebPConfig config;
    if (!WebPConfigInit(&config) || !WebPConfigPreset(&config, WEBP_PRESET_DEFAULT, quality)) {
        return false;
    }
    config.quality = quality;
    config.method = 0;
    config.thread_level = 1;

    WebPPicture pic;
    if (!WebPPictureInit(&pic)) return false;
    pic.use_argb = 1;
    pic.width = kTargetSize;
    pic.height = kTargetSize;

    WebPMemoryWriter writer;
    WebPMemoryWriterInit(&writer);
    pic.writer = WebPMemoryWrite;
    pic.custom_ptr = &writer;

    const bool ok =
        WebPPictureImportRGBA(&pic, rgba.data(), kTargetSize * 4) &&
        WebPEncode(&config, &pic);
    if (ok) {
        out_bytes->assign(writer.mem, writer.mem + writer.size);
    }
    WebPMemoryWriterClear(&writer);
    WebPPictureFree(&pic);
    return ok && !out_bytes->empty();
}

// --- Minimal GIF89a encoder (6x7x6 palette + index 255 transparent, NETSCAPE2.0 loop) ---

struct GifBitWriter {
    std::vector<uint8_t> block;
    std::vector<uint8_t>* out;
    uint32_t bit_buf = 0;
    int bit_count = 0;

    explicit GifBitWriter(std::vector<uint8_t>* dst) : out(dst) { block.reserve(255); }

    void EmitByte(uint8_t b) {
        block.push_back(b);
        if (block.size() == 255) FlushBlock();
    }

    void WriteBits(uint32_t code, int num_bits) {
        bit_buf |= (code << bit_count);
        bit_count += num_bits;
        while (bit_count >= 8) {
            EmitByte(static_cast<uint8_t>(bit_buf & 0xFF));
            bit_buf >>= 8;
            bit_count -= 8;
        }
    }

    void FlushBlock() {
        if (block.empty()) return;
        out->push_back(static_cast<uint8_t>(block.size()));
        out->insert(out->end(), block.begin(), block.end());
        block.clear();
    }

    void Finish() {
        if (bit_count > 0) EmitByte(static_cast<uint8_t>(bit_buf & 0xFF));
        FlushBlock();
        out->push_back(0x00);  // Block terminator.
    }
};

void WriteLe16(std::vector<uint8_t>* out, uint16_t v) {
    out->push_back(static_cast<uint8_t>(v & 0xFF));
    out->push_back(static_cast<uint8_t>((v >> 8) & 0xFF));
}

void WriteGifLzw(const std::vector<uint8_t>& indices, std::vector<uint8_t>* out) {
    constexpr int kMinCodeSize = 8;
    constexpr int kClearCode = 256;
    constexpr int kEoiCode = 257;
    constexpr int kMaxCodes = 4096;

    out->push_back(kMinCodeSize);
    GifBitWriter bw(out);

    // Hash table mapping (prefix << 8 | k) -> code.
    constexpr int kHashSize = 8192;
    std::vector<int32_t> keys(kHashSize, -1);
    std::vector<int16_t> codes(kHashSize, 0);

    auto reset_dict = [&]() {
        std::fill(keys.begin(), keys.end(), -1);
    };

    int code_size = kMinCodeSize + 1;
    int next_code = kEoiCode + 1;
    reset_dict();
    bw.WriteBits(kClearCode, code_size);

    if (indices.empty()) {
        bw.WriteBits(kEoiCode, code_size);
        bw.Finish();
        return;
    }

    int prefix = indices[0];
    for (size_t i = 1; i < indices.size(); ++i) {
        const int k = indices[i];
        const int32_t key = (prefix << 8) | k;
        int slot = ((key * 2654435761u) >> 19) & (kHashSize - 1);
        bool found = false;
        while (keys[slot] != -1) {
            if (keys[slot] == key) {
                prefix = codes[slot];
                found = true;
                break;
            }
            slot = (slot + 1) & (kHashSize - 1);
        }
        if (found) continue;

        bw.WriteBits(static_cast<uint32_t>(prefix), code_size);
        if (next_code < kMaxCodes) {
            keys[slot] = key;
            codes[slot] = static_cast<int16_t>(next_code);
            if (next_code == (1 << code_size) && code_size < 12) {
                ++code_size;
            }
            ++next_code;
        } else {
            bw.WriteBits(kClearCode, code_size);
            reset_dict();
            code_size = kMinCodeSize + 1;
            next_code = kEoiCode + 1;
        }
        prefix = k;
    }
    bw.WriteBits(static_cast<uint32_t>(prefix), code_size);
    bw.WriteBits(kEoiCode, code_size);
    bw.Finish();
}

// Uniform 6x7x6 RGB palette (252 colors) + index 255 transparent; 2x2 Bayer dither.
std::vector<uint8_t> QuantizeFrameToGifIndices(const uint8_t* rgba, int w, int h) {
    static constexpr int kBayer[4] = {-12, 4, 12, -4};
    std::vector<uint8_t> idx(static_cast<size_t>(w) * h);
    for (int y = 0; y < h; ++y) {
        const int by = (y & 1) << 1;
        for (int x = 0; x < w; ++x) {
            const uint8_t* p = rgba + (static_cast<size_t>(y) * w + x) * 4;
            if (p[3] < 128) {
                idx[static_cast<size_t>(y) * w + x] = 255;
                continue;
            }
            const int d = kBayer[by | (x & 1)];
            const int r = std::clamp(p[0] + d, 0, 255) * 5 / 255;
            const int g = std::clamp(p[1] + d, 0, 255) * 6 / 255;
            const int b = std::clamp(p[2] + d, 0, 255) * 5 / 255;
            idx[static_cast<size_t>(y) * w + x] = static_cast<uint8_t>((r * 7 + g) * 6 + b);
        }
    }
    return idx;
}

std::vector<uint8_t> DownscaleIfLarger(const uint8_t* src, int src_w, int src_h, int dst_w, int dst_h) {
    if (src_w == dst_w && src_h == dst_h) {
        return std::vector<uint8_t>(src, src + static_cast<size_t>(src_w) * src_h * 4);
    }
    std::vector<uint8_t> dst(static_cast<size_t>(dst_w) * dst_h * 4);
    for (int y = 0; y < dst_h; ++y) {
        const int sy = std::min(y * src_h / dst_h, src_h - 1);
        for (int x = 0; x < dst_w; ++x) {
            const int sx = std::min(x * src_w / dst_w, src_w - 1);
            std::memcpy(
                dst.data() + (static_cast<size_t>(y) * dst_w + x) * 4,
                src + (static_cast<size_t>(sy) * src_w + sx) * 4,
                4
            );
        }
    }
    return dst;
}

}  // namespace

extern "C" JNIEXPORT jint JNICALL
Java_com_jdmakes_yolker_StickerNormalizer_nativeConvertWebpToGif(
    JNIEnv* env,
    jobject /* thiz */,
    jstring input_path_j,
    jstring output_path_j
) {
    const auto t0 = std::chrono::steady_clock::now();
    if (input_path_j == nullptr || output_path_j == nullptr) return kStatusError;
    const char* input_path = env->GetStringUTFChars(input_path_j, nullptr);
    const char* output_path = env->GetStringUTFChars(output_path_j, nullptr);
    if (input_path == nullptr || output_path == nullptr) {
        if (input_path != nullptr) env->ReleaseStringUTFChars(input_path_j, input_path);
        if (output_path != nullptr) env->ReleaseStringUTFChars(output_path_j, output_path);
        return kStatusError;
    }

    auto release = [&]() {
        env->ReleaseStringUTFChars(input_path_j, input_path);
        env->ReleaseStringUTFChars(output_path_j, output_path);
    };

    std::vector<uint8_t> input_bytes;
    if (!ReadFileBytes(input_path, &input_bytes)) {
        release();
        return kStatusError;
    }

    WebPData data = {input_bytes.data(), input_bytes.size()};
    WebPAnimDecoderOptions dec_options;
    if (!WebPAnimDecoderOptionsInit(&dec_options)) {
        release();
        return kStatusError;
    }
    dec_options.color_mode = MODE_RGBA;
    WebPAnimDecoder* dec = WebPAnimDecoderNew(&data, &dec_options);
    if (dec == nullptr) {
        release();
        return kStatusError;
    }

    WebPAnimInfo info;
    if (!WebPAnimDecoderGetInfo(dec, &info) || info.canvas_width == 0 || info.canvas_height == 0) {
        WebPAnimDecoderDelete(dec);
        release();
        return kStatusError;
    }

    const int src_w = static_cast<int>(info.canvas_width);
    const int src_h = static_cast<int>(info.canvas_height);
    const int max_edge = std::max(src_w, src_h);
    const double scale = max_edge > kTargetSize ? static_cast<double>(kTargetSize) / max_edge : 1.0;
    const int out_w = std::max(1, static_cast<int>(std::lround(src_w * scale)));
    const int out_h = std::max(1, static_cast<int>(std::lround(src_h * scale)));

    std::vector<uint8_t> gif;
    gif.reserve(input_bytes.size() + 4096);

    // GIF89a Header.
    const char header[] = "GIF89a";
    gif.insert(gif.end(), header, header + 6);
    WriteLe16(&gif, static_cast<uint16_t>(out_w));
    WriteLe16(&gif, static_cast<uint16_t>(out_h));
    gif.push_back(0xF7);  // Global color table flag + 8-bit color resolution + 256 colors.
    gif.push_back(255);   // Background color index (transparent).
    gif.push_back(0);     // Pixel aspect ratio.

    // Global Color Table: 6x7x6 uniform RGB (252 entries) + 4 padding (index 255 = transparent).
    for (int r = 0; r < 6; ++r) {
        for (int g = 0; g < 7; ++g) {
            for (int b = 0; b < 6; ++b) {
                gif.push_back(static_cast<uint8_t>(r * 255 / 5));
                gif.push_back(static_cast<uint8_t>(g * 255 / 6));
                gif.push_back(static_cast<uint8_t>(b * 255 / 5));
            }
        }
    }
    for (int i = 252; i < 256; ++i) {
        gif.push_back(0);
        gif.push_back(0);
        gif.push_back(0);
    }

    // NETSCAPE2.0 infinite looping extension (when animated).
    if (info.frame_count > 1) {
        const uint8_t loop_ext[] = {
            0x21, 0xFF, 0x0B,
            'N', 'E', 'T', 'S', 'C', 'A', 'P', 'E', '2', '.', '0',
            0x03, 0x01,
            static_cast<uint8_t>(info.loop_count & 0xFF),
            static_cast<uint8_t>((info.loop_count >> 8) & 0xFF),
            0x00,
        };
        gif.insert(gif.end(), loop_ext, loop_ext + sizeof(loop_ext));
    }

    int prev_timestamp = 0;
    int frame_count = 0;
    while (WebPAnimDecoderHasMoreFrames(dec)) {
        uint8_t* frame_buf = nullptr;
        int timestamp = 0;
        if (!WebPAnimDecoderGetNext(dec, &frame_buf, &timestamp)) break;
        const int duration_ms = std::max(timestamp - prev_timestamp, 20);
        prev_timestamp = timestamp;
        const uint16_t delay_cs = static_cast<uint16_t>(std::max(2, (duration_ms + 5) / 10));

        // Graphic Control Extension: disposal=2 (restore to transparent bg), transparency=1 (index 255).
        gif.push_back(0x21);
        gif.push_back(0xF9);
        gif.push_back(0x04);
        gif.push_back(0x09);  // (2 << 2) | 0x01
        WriteLe16(&gif, delay_cs);
        gif.push_back(255);   // Transparent color index.
        gif.push_back(0x00);

        // Image Descriptor.
        gif.push_back(0x2C);
        WriteLe16(&gif, 0);
        WriteLe16(&gif, 0);
        WriteLe16(&gif, static_cast<uint16_t>(out_w));
        WriteLe16(&gif, static_cast<uint16_t>(out_h));
        gif.push_back(0x00);

        const auto scaled = DownscaleIfLarger(frame_buf, src_w, src_h, out_w, out_h);
        const auto indices = QuantizeFrameToGifIndices(scaled.data(), out_w, out_h);
        WriteGifLzw(indices, &gif);
        ++frame_count;
    }
    WebPAnimDecoderDelete(dec);

    gif.push_back(0x3B);  // GIF trailer.

    int status = kStatusError;
    if (frame_count > 0 && WriteFileBytes(output_path, gif.data(), gif.size())) {
        const auto ms = std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::steady_clock::now() - t0
        ).count();
        __android_log_print(
            ANDROID_LOG_DEBUG,
            kTag,
            "WebP->GIF %dx%d (%d frames) -> %zu B in %lld ms",
            out_w,
            out_h,
            frame_count,
            gif.size(),
            static_cast<long long>(ms)
        );
        status = kStatusNormalized;
    }

    release();
    return status;
}

extern "C" JNIEXPORT void JNICALL
Java_com_jdmakes_yolker_StickerNormalizer_nativeCancelOlderThan(
    JNIEnv* /* env */,
    jobject /* thiz */,
    jlong generation
) {
    int64_t cur = g_cancel_generation.load(std::memory_order_relaxed);
    while (generation > cur && !g_cancel_generation.compare_exchange_weak(cur, generation)) {
    }
}

extern "C" JNIEXPORT jint JNICALL
Java_com_jdmakes_yolker_StickerNormalizer_nativeNormalizeForWhatsApp(
    JNIEnv* env,
    jobject /* thiz */,
    jstring input_path_j,
    jstring output_path_j,
    jlong cancel_token
) {
    const auto t0 = std::chrono::steady_clock::now();
    if (input_path_j == nullptr || output_path_j == nullptr) return kStatusError;
    const char* input_path = env->GetStringUTFChars(input_path_j, nullptr);
    const char* output_path = env->GetStringUTFChars(output_path_j, nullptr);
    if (input_path == nullptr || output_path == nullptr) {
        if (input_path != nullptr) env->ReleaseStringUTFChars(input_path_j, input_path);
        if (output_path != nullptr) env->ReleaseStringUTFChars(output_path_j, output_path);
        return kStatusError;
    }

    auto release = [&]() {
        env->ReleaseStringUTFChars(input_path_j, input_path);
        env->ReleaseStringUTFChars(output_path_j, output_path);
    };

    std::vector<uint8_t> input_bytes;
    if (!ReadFileBytes(input_path, &input_bytes)) {
        release();
        return kStatusError;
    }

    WebPData data = {input_bytes.data(), input_bytes.size()};
    WebPAnimDecoderOptions dec_options;
    if (!WebPAnimDecoderOptionsInit(&dec_options)) {
        release();
        return kStatusError;
    }
    dec_options.color_mode = MODE_RGBA;
    WebPAnimDecoder* dec = WebPAnimDecoderNew(&data, &dec_options);
    if (dec == nullptr) {
        release();
        return kStatusError;
    }

    WebPAnimInfo info;
    if (!WebPAnimDecoderGetInfo(dec, &info)) {
        WebPAnimDecoderDelete(dec);
        release();
        return kStatusError;
    }

    const bool is_animated = info.frame_count > 1;
    const size_t max_bytes = is_animated ? kMaxAnimatedBytes : kMaxStaticBytes;
    if (info.canvas_width == kTargetSize &&
        info.canvas_height == kTargetSize &&
        input_bytes.size() <= max_bytes) {
        WebPAnimDecoderDelete(dec);
        release();
        return kStatusAlreadyOk;
    }

    std::vector<DecodedFrame> frames;
    frames.reserve(info.frame_count);
    int prev_timestamp = 0;
    bool cancelled = false;
    while (WebPAnimDecoderHasMoreFrames(dec)) {
        if (IsCancelled(cancel_token)) {
            cancelled = true;
            break;
        }
        uint8_t* frame_buf = nullptr;
        int timestamp = 0;
        if (!WebPAnimDecoderGetNext(dec, &frame_buf, &timestamp)) break;
        const int duration = std::max(timestamp - prev_timestamp, kMinFrameDurationMs);
        prev_timestamp = timestamp;
        frames.push_back(DecodedFrame{
            FitContainTo512(frame_buf, static_cast<int>(info.canvas_width), static_cast<int>(info.canvas_height)),
            duration,
        });
    }
    WebPAnimDecoderDelete(dec);

    if (cancelled) {
        release();
        return kStatusCancelled;
    }
    if (frames.empty()) {
        release();
        return kStatusError;
    }

    std::vector<uint8_t> best_bytes;
    bool found_within_budget = false;

    if (!is_animated) {
        const float qualities[] = {75.f, 45.f};
        for (float q : qualities) {
            std::vector<uint8_t> candidate;
            if (!EncodeStatic(frames.front().rgba, q, &candidate)) continue;
            best_bytes = std::move(candidate);
            if (best_bytes.size() <= kMaxStaticBytes) {
                found_within_budget = true;
                break;
            }
        }
    } else {
        const float est_q = EstimateInitialAnimQuality(frames.size());
        const float qualities[] = {est_q, std::max(20.f, est_q - 25.f)};
        for (float q : qualities) {
            std::vector<uint8_t> candidate;
            if (!EncodeAnimated(frames, q, static_cast<int>(info.loop_count), cancel_token, &candidate, &cancelled)) {
                if (cancelled) break;
                continue;
            }
            best_bytes = std::move(candidate);
            if (best_bytes.size() <= kMaxAnimatedBytes) {
                found_within_budget = true;
                break;
            }
        }
        if (!cancelled && !found_within_budget && frames.size() > 1) {
            const auto reduced = DropEverySecondFrame(frames);
            const float reduced_q[] = {45.f, 25.f};
            for (float q : reduced_q) {
                std::vector<uint8_t> candidate;
                if (!EncodeAnimated(reduced, q, static_cast<int>(info.loop_count), cancel_token, &candidate, &cancelled)) {
                    if (cancelled) break;
                    continue;
                }
                best_bytes = std::move(candidate);
                if (best_bytes.size() <= kMaxAnimatedBytes) {
                    found_within_budget = true;
                    break;
                }
            }
        }
    }

    if (cancelled) {
        release();
        return kStatusCancelled;
    }

    int status = kStatusError;
    if (!best_bytes.empty() && WriteFileBytes(output_path, best_bytes.data(), best_bytes.size())) {
        const auto ms = std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::steady_clock::now() - t0
        ).count();
        __android_log_print(
            ANDROID_LOG_DEBUG,
            kTag,
            "Turbo %ux%u (%zu B, %u frames) -> 512x512 (%zu B) budget=%d in %lld ms",
            info.canvas_width,
            info.canvas_height,
            input_bytes.size(),
            info.frame_count,
            best_bytes.size(),
            found_within_budget ? 1 : 0,
            static_cast<long long>(ms)
        );
        status = found_within_budget ? kStatusNormalized : kStatusOverBudget;
    }

    release();
    return status;
}
