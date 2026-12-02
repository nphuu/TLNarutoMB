#pragma once

#include <cstddef>
#include <cstdint>
#include <deque>
#include <list>
#include <string>
#include <unordered_map>
#include <utility>
#include <vector>

namespace naruto {

struct Rect {
    int x = 0;
    int y = 0;
    int w = 0;
    int h = 0;
};

Rect clampRect(Rect r, int bufW, int bufH, int insetPx = 4);

bool cropRgbaBuffer(
    const uint8_t* src,
    size_t srcCapacity,
    int bufW,
    int bufH,
    int rowStride,
    int pixelStride,
    Rect crop,
    uint8_t* dstRgba,
    int dstStride
);

class FrameChangeDetector {
public:
    static constexpr int kGrid = 8;
    static constexpr int kCells = kGrid * kGrid;

    struct Signature {
        uint8_t luma[kCells]{};
        uint8_t edge[kCells]{};
    };

    bool computeSignature(
        const uint8_t* src,
        size_t srcCapacity,
        int bufW,
        int bufH,
        int rowStride,
        int pixelStride,
        Rect crop,
        Signature& out
    ) const;

    static bool isDifferent(const Signature& a, const Signature& b);

    // Returns true when region changed AND typewriter animation settled (or forced).
    bool shouldTriggerOcr(
        const uint8_t* src,
        size_t srcCapacity,
        int bufW,
        int bufH,
        int rowStride,
        int pixelStride,
        Rect crop
    );

    void forceNext() { forceNext_ = true; }
    void reset();

private:
    Signature lastTriggered_{};
    Signature prevTick_{};
    bool hasLastTriggered_ = false;
    bool forceNext_ = true;
    int pendingTicks_ = 0;
};

enum class PlanAction : int {
    SKIP = 0,
    HIT_LOCAL = 1,
    CALL_API = 2
};

struct TranslatePlan {
    PlanAction action = PlanAction::SKIP;
    std::string normalizedZh;
    std::string localVi;
    std::string requestJson;
};

class TranslatorEngine {
public:
    explicit TranslatorEngine(size_t cacheCapacity = 160);

    static std::string normalizeOcrText(const std::string& raw);
    static bool hasChinese(const std::string& utf8);
    static bool isSubstantiallySame(const std::string& a, const std::string& b);

    TranslatePlan prepare(const std::string& rawOcr, const std::string& model, bool forceRetranslate = false);

    // Parses Gemini JSON response; caches & records context only on HTTP 200 success.
    std::string commitApiResponse(const std::string& normalizedZh, int httpCode, const std::string& responseBody, bool& outOk);

    void clearContext();

    static std::string jsonEscape(const std::string& s);
    static std::string parseGeminiText(const std::string& json, std::string& outError);

private:
    std::string lookupExactGlossary(const std::string& zh) const;
    std::string buildGlossaryHints(const std::string& zh) const;
    std::string buildGeminiPayload(const std::string& zh, const std::string& model) const;

    void putCache(const std::string& zh, const std::string& vi);
    bool getCache(const std::string& zh, std::string& outVi);

    size_t capacity_;
    using ListItem = std::pair<std::string, std::string>;
    std::list<ListItem> lruList_;
    std::unordered_map<std::string, std::list<ListItem>::iterator> lruMap_;

    std::deque<std::pair<std::string, std::string>> history_; // rolling 2-turn story context
    std::string lastDisplayedZh_;
};

} // namespace naruto
