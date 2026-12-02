#include <cassert>
#include <cstdint>
#include <cstdio>
#include <vector>

#include "../app/src/main/cpp/core_engine.hpp"

int main() {
    using namespace naruto;

    // 1. Test clampRect & cropRgbaBuffer with GPU stride padding
    const int W = 320, H = 180, stride = W * 4 + 64;
    std::vector<uint8_t> frame(static_cast<size_t>(H) * stride, 20);
    for (int y = 100; y < 150; ++y) {
        for (int x = 50; x < 250; ++x) {
            uint8_t* p = &frame[static_cast<size_t>(y) * stride + x * 4];
            p[0] = static_cast<uint8_t>(x & 0xFF);
            p[1] = static_cast<uint8_t>(y & 0xFF);
            p[2] = 180;
            p[3] = 255;
        }
    }

    Rect clamped = clampRect({-10, 100, 100, 60}, W, H, 4);
    assert(clamped.x == 0 && clamped.y == 104 && clamped.w == 86 && clamped.h == 52);

    Rect roi{50, 100, 40, 20};
    std::vector<uint8_t> dst(static_cast<size_t>(roi.w * roi.h * 4), 0);
    assert(cropRgbaBuffer(frame.data(), frame.size(), W, H, stride, 4, roi, dst.data(), roi.w * 4));
    assert(dst[0] == 50 && dst[1] == 100 && dst[2] == 180 && dst[3] == 255);
    // Reject truncated buffer capacity
    assert(!cropRgbaBuffer(frame.data(), 128, W, H, stride, 4, roi, dst.data(), roi.w * 4));

    // 2. Test FrameChangeDetector typewriter settle gate
    FrameChangeDetector det;
    Rect box{40, 90, 220, 60};
    // Initial frame triggers immediately
    assert(det.shouldTriggerOcr(frame.data(), frame.size(), W, H, stride, 4, box));
    // Unchanged frame skips
    assert(!det.shouldTriggerOcr(frame.data(), frame.size(), W, H, stride, 4, box));

    // Typewriter half-line appears: differs from lastTriggered -> waits to settle
    for (int y = 105; y < 135; ++y) {
        for (int x = 60; x < 140; ++x) {
            uint8_t* p = &frame[static_cast<size_t>(y) * stride + x * 4];
            p[0] = (x % 2 == 0) ? 250 : 15;
            p[1] = p[0];
            p[2] = p[0];
        }
    }
    assert(!det.shouldTriggerOcr(frame.data(), frame.size(), W, H, stride, 4, box));

    // Next tick: typewriter stopped moving -> settled -> triggers!
    assert(det.shouldTriggerOcr(frame.data(), frame.size(), W, H, stride, 4, box));
    // Subsequent identical tick skips again
    assert(!det.shouldTriggerOcr(frame.data(), frame.size(), W, H, stride, 4, box));

    // 3. Test TranslatorEngine: noise filter, exact Naruto glossary, Gemini JSON & context
    TranslatorEngine eng(32);

    // Pure HUD numbers ignored
    auto pNoise = eng.prepare("60 FPS  18ms", "gemini-2.5-flash");
    assert(pNoise.action == PlanAction::SKIP);

    // Exact Tencent Naruto Mobile mode name -> instant 0ms local translation
    auto pExact = eng.prepare("  决斗场 \n ", "gemini-2.5-flash");
    assert(pExact.action == PlanAction::HIT_LOCAL);
    assert(pExact.localVi == "Đấu Trường Quyết Đấu");

    // Full story line -> builds Gemini payload with Naruto glossary + thinkingBudget:0
    const char* line1 = "卡卡西：鸣人，准备使用螺旋丸突破敌人的霸体！";
    auto pApi = eng.prepare(line1, "gemini-2.5-flash");
    assert(pApi.action == PlanAction::CALL_API);
    assert(pApi.requestJson.find("thinkingBudget\":0") != std::string::npos);
    assert(pApi.requestJson.find("Kakashi") != std::string::npos);
    assert(pApi.requestJson.find("Rasengan") != std::string::npos);
    assert(pApi.requestJson.find("Bá Thể") != std::string::npos);

    // Parse Gemini response containing both a thought part and real Vietnamese translation
    const char* mockGeminiOk = R"({
      "candidates": [{
        "content": {
          "parts": [
            {"text": "internal reasoning", "thought": true},
            {"text": "Kakashi: Naruto, chuẩn bị dùng Rasengan phá Bá Thể của địch!"}
          ]
        }
      }]
    })";
    bool ok = false;
    std::string vi1 = eng.commitApiResponse(pApi.normalizedZh, 200, mockGeminiOk, ok);
    assert(ok);
    assert(vi1 == "Kakashi: Naruto, chuẩn bị dùng Rasengan phá Bá Thể của địch!");

    // Punctuation jitter on same displayed line -> skipped (zero duplicate flicker)
    auto pJitter = eng.prepare("卡卡西: 鸣人, 准备使用螺旋丸突破敌人的霸体!", "gemini-2.5-flash");
    assert(pJitter.action == PlanAction::SKIP);

    // Dialogue box closes (empty/no Chinese) -> clears active state, then re-showing hits LRU cache
    auto pEmpty = eng.prepare("", "gemini-2.5-flash");
    assert(pEmpty.action == PlanAction::SKIP);
    auto pCached = eng.prepare(line1, "gemini-2.5-flash");
    assert(pCached.action == PlanAction::HIT_LOCAL);
    assert(pCached.localVi == vi1);

    // Next story line includes previous turn in rolling context
    auto pLine2 = eng.prepare("鸣人：明白，卡卡西老师！", "gemini-2.5-flash");
    assert(pLine2.action == PlanAction::CALL_API);
    assert(pLine2.requestJson.find("Ngữ cảnh trước") != std::string::npos);

    // HTTP error does not poison cache
    const char* mockErr = R"({"error":{"code":429,"message":"Quota exceeded"}})";
    bool okErr = true;
    std::string errMsg = eng.commitApiResponse(pLine2.normalizedZh, 429, mockErr, okErr);
    assert(!okErr);
    assert(errMsg.find("Quota exceeded") != std::string::npos);
    auto pRetry = eng.prepare("鸣人：明白，卡卡西老师！", "gemini-2.5-flash");
    assert(pRetry.action == PlanAction::CALL_API);

    std::puts("ALL C++ CORE ENGINE CHECKS PASSED");
    return 0;
}
