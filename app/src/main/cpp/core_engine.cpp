#include "core_engine.hpp"

#include <algorithm>
#include <cmath>
#include <cstring>

namespace naruto {

namespace {

struct GlossaryEntry {
    const char* zh;
    const char* vi;
};

// Curated Tencent Naruto Mobile (火影忍者手游) terminology & character names
constexpr GlossaryEntry kGlossary[] = {
    {"万花筒写轮眼", "Mangekyou Sharingan"},
    {"影分身之术", "Ảnh Phân Thân Chi Thuật"},
    {"多重影分身", "Đa Trọng Ảnh Phân Thân"},
    {"螺旋手里剑", "Rasenshuriken"},
    {"大玉螺旋丸", "Đại Ngọc Rasengan"},
    {"飞雷神之术", "Phi Lôi Thần Chi Thuật"},
    {"秽土转生", "Uế Thổ Chuyển Sinh"},
    {"仙人模式", "Hiền Nhân Thuật"},
    {"须佐能乎", "Susanoo"},
    {"神罗天征", "Thần La Thiên Chinh"},
    {"万象天引", "Vạn Tượng Thiên Dẫn"},
    {"地爆天星", "Địa Bạo Thiên Tinh"},
    {"豪火球之术", "Hào Hỏa Cầu Chi Thuật"},
    {"八门遁甲", "Bát Môn Độn Giáp"},
    {"百豪之术", "Bách Hào Chi Thuật"},
    {"漩涡鸣人", "Uzumaki Naruto"},
    {"宇智波佐助", "Uchiha Sasuke"},
    {"旗木卡卡西", "Hatake Kakashi"},
    {"宇智波鼬", "Uchiha Itachi"},
    {"宇智波斑", "Uchiha Madara"},
    {"宇智波带土", "Uchiha Obito"},
    {"宇智波止水", "Uchiha Shisui"},
    {"波风水门", "Namikaze Minato"},
    {"千手柱间", "Senju Hashirama"},
    {"千手扉间", "Senju Tobirama"},
    {"猿飞日斩", "Sarutobi Hiruzen"},
    {"干柿鬼鲛", "Hoshigaki Kisame"},
    {"日向雏田", "Hyuga Hinata"},
    {"日向宁次", "Hyuga Neji"},
    {"奈良鹿丸", "Nara Shikamaru"},
    {"春野樱", "Haruno Sakura"},
    {"自来也", "Jiraiya"},
    {"大蛇丸", "Orochimaru"},
    {"卡卡西", "Kakashi"},
    {"我爱罗", "Gaara"},
    {"迈特凯", "Might Guy"},
    {"洛克李", "Rock Lee"},
    {"奇拉比", "Killer Bee"},
    {"迪达拉", "Deidara"},
    {"药师兜", "Yakushi Kabuto"},
    {"木叶隐村", "Làng Lá"},
    {"砂隐村", "Làng Cát"},
    {"雾隐村", "Làng Sương Mù"},
    {"云隐村", "Làng Mây"},
    {"岩隐村", "Làng Đá"},
    {"写轮眼", "Sharingan"},
    {"轮回眼", "Rinnegan"},
    {"人柱力", "Jinchuuriki"},
    {"查克拉", "Chakra"},
    {"螺旋丸", "Rasengan"},
    {"替身术", "Thế Thân Thuật"},
    {"通灵术", "Thông Linh Thuật"},
    {"通灵兽", "Thông Linh Thú"},
    {"决斗场", "Đấu Trường Quyết Đấu"},
    {"段位赛", "Đấu Xếp Hạng"},
    {"高级招募", "Chiêu Mộ Cao Cấp"},
    {"限定招募", "Chiêu Mộ Giới Hạn"},
    {"普通招募", "Chiêu Mộ Thường"},
    {"丰饶之间", "Phong Nhiêu Chi Gian"},
    {"小队突袭", "Tiểu Đội Đột Kích"},
    {"生存挑战", "Thử Thách Sinh Tồn"},
    {"修行之路", "Con Đường Tu Hành"},
    {"秘境探险", "Thám Hiểm Bí Cảnh"},
    {"天地战场", "Chiến Trường Thiên Địa"},
    {"要塞争霸", "Tranh Bá Pháo Đài"},
    {"忍话剧", "Kịch Nhẫn Giả"},
    {"奥义点", "Điểm Áo Nghĩa"},
    {"普通攻击", "Đánh Thường"},
    {"冷却时间", "Thời Gian Hồi Chiêu"},
    {"鸣人", "Naruto"},
    {"佐助", "Sasuke"},
    {"小樱", "Sakura"},
    {"纲手", "Tsunade"},
    {"水门", "Minato"},
    {"带土", "Obito"},
    {"阿飞", "Tobi"},
    {"佩恩", "Pain"},
    {"长门", "Nagato"},
    {"小南", "Konan"},
    {"飞段", "Hidan"},
    {"角都", "Kakuzu"},
    {"鬼鲛", "Kisame"},
    {"雏田", "Hinata"},
    {"宁次", "Neji"},
    {"鹿丸", "Shikamaru"},
    {"小李", "Rock Lee"},
    {"九尾", "Cửu Vĩ"},
    {"尾兽", "Vĩ Thú"},
    {"木叶", "Làng Lá"},
    {"火影", "Hokage"},
    {"风影", "Kazekage"},
    {"雷影", "Raikage"},
    {"土影", "Tsuchikage"},
    {"水影", "Mizukage"},
    {"暗部", "Ám Bộ"},
    {"白眼", "Byakugan"},
    {"千鸟", "Chidori"},
    {"天照", "Amaterasu"},
    {"月读", "Tsukuyomi"},
    {"神威", "Kamui"},
    {"奥义", "Áo Nghĩa"},
    {"秘卷", "Bí Quyển"},
    {"通灵", "Thông Linh"},
    {"替身", "Thế Thân"},
    {"霸体", "Bá Thể"},
    {"无敌", "Vô Địch"},
    {"抓取", "Chộp Giữ"},
    {"扫地", "Quét Đất"},
    {"浮空", "Hất Tung"},
    {"硬直", "Khựng"},
    {"连击", "Liên Kích"},
    {"暴击", "Bạo Kích"},
    {"战力", "Lực Chiến"},
    {"天赋", "Thiên Phú"},
    {"忍具", "Nhẫn Cụ"},
    {"饰品", "Trang Sức"},
    {"神器", "Thần Khí"},
    {"勾玉", "Câu Ngọc"},
    {"组织", "Tổ Chức"},
    {"铜币", "Đồng Xu"},
    {"金币", "Vàng"},
    {"点券", "Điểm Quyền"},
    {"体力", "Thể Lực"},
    {"碎片", "Mảnh Ghép"}
};

bool nextCodepoint(const std::string& s, size_t& i, uint32_t& cp) {
    if (i >= s.size()) return false;
    uint8_t b0 = static_cast<uint8_t>(s[i]);
    if (b0 < 0x80) {
        cp = b0;
        i += 1;
        return true;
    }
    if ((b0 & 0xE0) == 0xC0 && i + 1 < s.size()) {
        cp = ((b0 & 0x1F) << 6) | (static_cast<uint8_t>(s[i + 1]) & 0x3F);
        i += 2;
        return true;
    }
    if ((b0 & 0xF0) == 0xE0 && i + 2 < s.size()) {
        cp = ((b0 & 0x0F) << 12) |
             ((static_cast<uint8_t>(s[i + 1]) & 0x3F) << 6) |
             (static_cast<uint8_t>(s[i + 2]) & 0x3F);
        i += 3;
        return true;
    }
    if ((b0 & 0xF8) == 0xF0 && i + 3 < s.size()) {
        cp = ((b0 & 0x07) << 18) |
             ((static_cast<uint8_t>(s[i + 1]) & 0x3F) << 12) |
             ((static_cast<uint8_t>(s[i + 2]) & 0x3F) << 6) |
             (static_cast<uint8_t>(s[i + 3]) & 0x3F);
        i += 4;
        return true;
    }
    cp = b0;
    i += 1;
    return true;
}

bool isCjkCodepoint(uint32_t cp) {
    return (cp >= 0x4E00 && cp <= 0x9FFF) ||
           (cp >= 0x3400 && cp <= 0x4DBF) ||
           (cp >= 0xF900 && cp <= 0xFAFF);
}

std::vector<uint32_t> extractCjk(const std::string& s) {
    std::vector<uint32_t> out;
    out.reserve(s.size() / 3);
    size_t i = 0;
    uint32_t cp = 0;
    while (nextCodepoint(s, i, cp)) {
        if (isCjkCodepoint(cp)) out.push_back(cp);
    }
    return out;
}

void appendUtf8(std::string& out, uint32_t cp) {
    if (cp <= 0x7F) {
        out.push_back(static_cast<char>(cp));
    } else if (cp <= 0x7FF) {
        out.push_back(static_cast<char>(0xC0 | (cp >> 6)));
        out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
    } else if (cp <= 0xFFFF) {
        out.push_back(static_cast<char>(0xE0 | (cp >> 12)));
        out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
        out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
    } else {
        out.push_back(static_cast<char>(0xF0 | (cp >> 18)));
        out.push_back(static_cast<char>(0x80 | ((cp >> 12) & 0x3F)));
        out.push_back(static_cast<char>(0x80 | ((cp >> 6) & 0x3F)));
        out.push_back(static_cast<char>(0x80 | (cp & 0x3F)));
    }
}

int hexVal(char c) {
    if (c >= '0' && c <= '9') return c - '0';
    if (c >= 'a' && c <= 'f') return c - 'a' + 10;
    if (c >= 'A' && c <= 'F') return c - 'A' + 10;
    return -1;
}

bool parseHex4(const std::string& s, size_t pos, uint32_t& out) {
    if (pos + 4 > s.size()) return false;
    uint32_t v = 0;
    for (size_t k = 0; k < 4; ++k) {
        int h = hexVal(s[pos + k]);
        if (h < 0) return false;
        v = (v << 4) | static_cast<uint32_t>(h);
    }
    out = v;
    return true;
}

// Reads a JSON string starting right AFTER the opening '"' and advances pos past closing '"'.
bool readJsonString(const std::string& json, size_t& pos, std::string& out) {
    out.clear();
    while (pos < json.size()) {
        char c = json[pos++];
        if (c == '"') return true;
        if (c == '\\') {
            if (pos >= json.size()) return false;
            char esc = json[pos++];
            switch (esc) {
                case '"': out.push_back('"'); break;
                case '\\': out.push_back('\\'); break;
                case '/': out.push_back('/'); break;
                case 'b': out.push_back('\b'); break;
                case 'f': out.push_back('\f'); break;
                case 'n': out.push_back('\n'); break;
                case 'r': break;
                case 't': out.push_back('\t'); break;
                case 'u': {
                    uint32_t u1 = 0;
                    if (!parseHex4(json, pos, u1)) return false;
                    pos += 4;
                    if (u1 >= 0xD800 && u1 <= 0xDBFF && pos + 6 <= json.size() &&
                        json[pos] == '\\' && json[pos + 1] == 'u') {
                        uint32_t u2 = 0;
                        if (parseHex4(json, pos + 2, u2) && u2 >= 0xDC00 && u2 <= 0xDFFF) {
                            pos += 6;
                            uint32_t cp = 0x10000 + (((u1 - 0xD800) << 10) | (u2 - 0xDC00));
                            appendUtf8(out, cp);
                            break;
                        }
                    }
                    appendUtf8(out, u1);
                    break;
                }
                default: out.push_back(esc); break;
            }
        } else if (c != '\r') {
            out.push_back(c);
        }
    }
    return false;
}

std::string trimString(const std::string& s) {
    size_t start = 0;
    while (start < s.size() && (s[start] == ' ' || s[start] == '\n' || s[start] == '\r' || s[start] == '\t')) {
        ++start;
    }
    size_t end = s.size();
    while (end > start && (s[end - 1] == ' ' || s[end - 1] == '\n' || s[end - 1] == '\r' || s[end - 1] == '\t')) {
        --end;
    }
    return s.substr(start, end - start);
}

} // namespace

Rect clampRect(Rect r, int bufW, int bufH, int insetPx) {
    if (bufW <= 0 || bufH <= 0) return {};
    r.x += insetPx;
    r.y += insetPx;
    r.w -= insetPx * 2;
    r.h -= insetPx * 2;
    if (r.x < 0) { r.w += r.x; r.x = 0; }
    if (r.y < 0) { r.h += r.y; r.y = 0; }
    if (r.x >= bufW || r.y >= bufH) return {};
    if (r.x + r.w > bufW) r.w = bufW - r.x;
    if (r.y + r.h > bufH) r.h = bufH - r.y;
    if (r.w < 12 || r.h < 12) return {};
    return r;
}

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
) {
    if (!src || !dstRgba || crop.w <= 0 || crop.h <= 0 || pixelStride < 4 || rowStride <= 0 || dstStride < crop.w * 4) {
        return false;
    }
    if (crop.x < 0 || crop.y < 0 || crop.x + crop.w > bufW || crop.y + crop.h > bufH) {
        return false;
    }
    const size_t lastOffset = static_cast<size_t>(crop.y + crop.h - 1) * static_cast<size_t>(rowStride) +
                              static_cast<size_t>(crop.x + crop.w - 1) * static_cast<size_t>(pixelStride) + 4;
    if (lastOffset > srcCapacity) {
        return false;
    }

    if (pixelStride == 4) {
        const size_t copyBytes = static_cast<size_t>(crop.w) * 4;
        for (int row = 0; row < crop.h; ++row) {
            const uint8_t* srcRow = src + static_cast<size_t>(crop.y + row) * rowStride + static_cast<size_t>(crop.x) * 4;
            uint8_t* dstRow = dstRgba + static_cast<size_t>(row) * dstStride;
            std::memcpy(dstRow, srcRow, copyBytes);
        }
    } else {
        for (int row = 0; row < crop.h; ++row) {
            const uint8_t* srcRow = src + static_cast<size_t>(crop.y + row) * rowStride + static_cast<size_t>(crop.x) * pixelStride;
            uint8_t* dstRow = dstRgba + static_cast<size_t>(row) * dstStride;
            for (int col = 0; col < crop.w; ++col) {
                std::memcpy(dstRow + col * 4, srcRow + col * pixelStride, 4);
            }
        }
    }
    return true;
}

bool FrameChangeDetector::computeSignature(
    const uint8_t* src,
    size_t srcCapacity,
    int bufW,
    int bufH,
    int rowStride,
    int pixelStride,
    Rect crop,
    Signature& out
) const {
    if (!src || crop.w < kGrid || crop.h < kGrid || pixelStride < 4 || rowStride <= 0) {
        return false;
    }
    if (crop.x < 0 || crop.y < 0 || crop.x + crop.w > bufW || crop.y + crop.h > bufH) {
        return false;
    }
    const size_t lastOffset = static_cast<size_t>(crop.y + crop.h - 1) * static_cast<size_t>(rowStride) +
                              static_cast<size_t>(crop.x + crop.w - 1) * static_cast<size_t>(pixelStride) + 4;
    if (lastOffset > srcCapacity) {
        return false;
    }

    constexpr int kSamples = 8;
    for (int gy = 0; gy < kGrid; ++gy) {
        const int y0 = crop.y + (gy * crop.h) / kGrid;
        const int y1 = crop.y + ((gy + 1) * crop.h) / kGrid;
        const int cellH = std::max(1, y1 - y0);

        for (int gx = 0; gx < kGrid; ++gx) {
            const int x0 = crop.x + (gx * crop.w) / kGrid;
            const int x1 = crop.x + ((gx + 1) * crop.w) / kGrid;
            const int cellW = std::max(1, x1 - x0);

            int lumaSum = 0;
            int edgeSum = 0;
            int count = 0;

            for (int sy = 0; sy < kSamples; ++sy) {
                const int py = y0 + (sy * cellH) / kSamples;
                const uint8_t* rowPtr = src + static_cast<size_t>(py) * rowStride;
                int prevLuma = -1;

                for (int sx = 0; sx < kSamples; ++sx) {
                    const int px = x0 + (sx * cellW) / kSamples;
                    const uint8_t* p = rowPtr + static_cast<size_t>(px) * pixelStride;
                    const int luma = (static_cast<int>(p[0]) * 77 +
                                      static_cast<int>(p[1]) * 150 +
                                      static_cast<int>(p[2]) * 29) >> 8;
                    lumaSum += luma;
                    if (prevLuma >= 0) {
                        edgeSum += std::abs(luma - prevLuma);
                    }
                    prevLuma = luma;
                    ++count;
                }
            }

            const int idx = gy * kGrid + gx;
            out.luma[idx] = static_cast<uint8_t>(lumaSum / std::max(1, count));
            out.edge[idx] = static_cast<uint8_t>(std::min(255, edgeSum / std::max(1, count - kSamples)));
        }
    }
    return true;
}

bool FrameChangeDetector::isDifferent(const Signature& a, const Signature& b) {
    int changedCells = 0;
    int totalDiff = 0;
    for (int i = 0; i < kCells; ++i) {
        const int dl = std::abs(static_cast<int>(a.luma[i]) - static_cast<int>(b.luma[i]));
        const int de = std::abs(static_cast<int>(a.edge[i]) - static_cast<int>(b.edge[i]));
        totalDiff += dl + de;
        if (dl >= 10 || de >= 8) {
            ++changedCells;
        }
    }
    return changedCells >= 2 || totalDiff >= 220;
}

bool FrameChangeDetector::shouldTriggerOcr(
    const uint8_t* src,
    size_t srcCapacity,
    int bufW,
    int bufH,
    int rowStride,
    int pixelStride,
    Rect crop
) {
    Signature cur{};
    if (!computeSignature(src, srcCapacity, bufW, bufH, rowStride, pixelStride, crop, cur)) {
        return false;
    }

    if (forceNext_ || !hasLastTriggered_) {
        lastTriggered_ = cur;
        prevTick_ = cur;
        hasLastTriggered_ = true;
        forceNext_ = false;
        pendingTicks_ = 0;
        return true;
    }

    if (!isDifferent(cur, lastTriggered_)) {
        prevTick_ = cur;
        pendingTicks_ = 0;
        return false;
    }

    // Region differs from last translated frame; wait until typewriter reveal settles (max 4 ticks).
    ++pendingTicks_;
    const bool settled = !isDifferent(cur, prevTick_) || pendingTicks_ >= 4;
    prevTick_ = cur;

    if (settled) {
        lastTriggered_ = cur;
        pendingTicks_ = 0;
        return true;
    }
    return false;
}

void FrameChangeDetector::reset() {
    hasLastTriggered_ = false;
    forceNext_ = true;
    pendingTicks_ = 0;
}

TranslatorEngine::TranslatorEngine(size_t cacheCapacity) : capacity_(std::max<size_t>(16, cacheCapacity)) {}

bool TranslatorEngine::hasChinese(const std::string& utf8) {
    size_t i = 0;
    uint32_t cp = 0;
    while (nextCodepoint(utf8, i, cp)) {
        if (isCjkCodepoint(cp)) return true;
    }
    return false;
}

std::string TranslatorEngine::normalizeOcrText(const std::string& raw) {
    std::string cleaned;
    cleaned.reserve(raw.size());
    bool prevSpace = true;

    for (size_t i = 0; i < raw.size(); ++i) {
        char c = raw[i];
        if (c == '\r') continue;
        if (c == '\n' || c == '\t' || c == ' ') {
            if (!prevSpace) {
                cleaned.push_back(c == '\n' ? '\n' : ' ');
                prevSpace = true;
            }
        } else {
            cleaned.push_back(c);
            prevSpace = false;
        }
    }

    cleaned = trimString(cleaned);
    if (!hasChinese(cleaned)) return {};
    return cleaned;
}

bool TranslatorEngine::isSubstantiallySame(const std::string& a, const std::string& b) {
    if (a == b) return true;
    if (a.empty() || b.empty()) return false;

    const auto ca = extractCjk(a);
    const auto cb = extractCjk(b);
    if (ca.empty() || cb.empty()) return false;
    if (ca == cb) return true; // Only ASCII/punctuation jittered

    // ponytail: O(N*M) LCS capped at 96 CJK chars; dialogue boxes rarely exceed 80 chars.
    const size_t n = std::min<size_t>(ca.size(), 96);
    const size_t m = std::min<size_t>(cb.size(), 96);
    if (std::min(n, m) < 12) return false;
    if (std::max(n, m) - std::min(n, m) > 2) return false;

    std::vector<int> dp(m + 1, 0);
    for (size_t i = 1; i <= n; ++i) {
        int prevDiag = 0;
        for (size_t j = 1; j <= m; ++j) {
            int temp = dp[j];
            if (ca[i - 1] == cb[j - 1]) {
                dp[j] = prevDiag + 1;
            } else {
                dp[j] = std::max(dp[j], dp[j - 1]);
            }
            prevDiag = temp;
        }
    }
    const double ratio = static_cast<double>(dp[m]) / static_cast<double>(std::max(n, m));
    return ratio >= 0.92;
}

std::string TranslatorEngine::lookupExactGlossary(const std::string& zh) const {
    for (const auto& entry : kGlossary) {
        if (zh == entry.zh) return entry.vi;
    }
    return {};
}

std::string TranslatorEngine::buildGlossaryHints(const std::string& zh) const {
    std::string hints;
    int matched = 0;
    for (const auto& entry : kGlossary) {
        if (zh.find(entry.zh) != std::string::npos) {
            if (matched > 0) hints += ", ";
            hints += entry.zh;
            hints += '=';
            hints += entry.vi;
            if (++matched >= 12) break;
        }
    }
    return hints;
}

void TranslatorEngine::putCache(const std::string& zh, const std::string& vi) {
    auto it = lruMap_.find(zh);
    if (it != lruMap_.end()) {
        it->second->second = vi;
        lruList_.splice(lruList_.begin(), lruList_, it->second);
        return;
    }
    if (lruList_.size() >= capacity_) {
        const auto& oldest = lruList_.back();
        lruMap_.erase(oldest.first);
        lruList_.pop_back();
    }
    lruList_.emplace_front(zh, vi);
    lruMap_[zh] = lruList_.begin();
}

bool TranslatorEngine::getCache(const std::string& zh, std::string& outVi) {
    auto it = lruMap_.find(zh);
    if (it == lruMap_.end()) return false;
    lruList_.splice(lruList_.begin(), lruList_, it->second);
    outVi = it->second->second;
    return true;
}

std::string TranslatorEngine::jsonEscape(const std::string& s) {
    std::string out;
    out.reserve(s.size() + 16);
    for (unsigned char c : s) {
        switch (c) {
            case '"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\n': out += "\\n"; break;
            case '\r': break;
            case '\t': out += "\\t"; break;
            default:
                if (c < 0x20) {
                    char buf[7];
                    static const char kHex[] = "0123456789abcdef";
                    buf[0] = '\\'; buf[1] = 'u'; buf[2] = '0'; buf[3] = '0';
                    buf[4] = kHex[(c >> 4) & 0xF];
                    buf[5] = kHex[c & 0xF];
                    buf[6] = '\0';
                    out += buf;
                } else {
                    out.push_back(static_cast<char>(c));
                }
                break;
        }
    }
    return out;
}

std::string TranslatorEngine::buildGeminiPayload(const std::string& zh, const std::string& model) const {
    const char* sysPrompt =
        "Bạn là máy dịch chuyên biệt cho game Naruto Mobile (火影忍者手游 - Tencent). "
        "Dịch câu tiếng Trung sang tiếng Việt tự nhiên, súc tích, đúng thuật ngữ anime Naruto và game đối kháng. "
        "Xưng hô chuẩn quan hệ nhân vật (cậu/tớ, thầy/em, ngài, ta/ngươi). "
        "CHỈ xuất bản dịch tiếng Việt, không giải thích, không ngoặc kép thừa.";

    std::string userPrompt;
    const std::string hints = buildGlossaryHints(zh);
    if (!hints.empty()) {
        userPrompt += "[Thuật ngữ: " + hints + "]\n";
    }
    if (!history_.empty()) {
        userPrompt += "[Ngữ cảnh trước:\n";
        for (const auto& turn : history_) {
            userPrompt += turn.first + " => " + turn.second + "\n";
        }
        userPrompt += "]\n";
    }
    userPrompt += "Dịch:\n" + zh;

    const bool disableThinking = (model.find("gemini-2.5-flash") != std::string::npos);

    std::string json = "{\"system_instruction\":{\"parts\":[{\"text\":\"";
    json += jsonEscape(sysPrompt);
    json += "\"}]},\"contents\":[{\"parts\":[{\"text\":\"";
    json += jsonEscape(userPrompt);
    json += "\"}]}],\"generationConfig\":{\"temperature\":0.15,\"maxOutputTokens\":256";
    if (disableThinking) {
        json += ",\"thinkingConfig\":{\"thinkingBudget\":0}";
    }
    json += "}}";
    return json;
}

TranslatePlan TranslatorEngine::prepare(const std::string& rawOcr, const std::string& model, bool forceRetranslate) {
    TranslatePlan plan;
    plan.normalizedZh = normalizeOcrText(rawOcr);
    if (plan.normalizedZh.empty()) {
        lastDisplayedZh_.clear();
        return plan;
    }

    if (!forceRetranslate && isSubstantiallySame(plan.normalizedZh, lastDisplayedZh_)) {
        return plan;
    }

    std::string cached;
    if (!forceRetranslate && getCache(plan.normalizedZh, cached)) {
        lastDisplayedZh_ = plan.normalizedZh;
        plan.action = PlanAction::HIT_LOCAL;
        plan.localVi = cached;
        return plan;
    }

    const std::string exact = lookupExactGlossary(plan.normalizedZh);
    if (!exact.empty()) {
        lastDisplayedZh_ = plan.normalizedZh;
        putCache(plan.normalizedZh, exact);
        plan.action = PlanAction::HIT_LOCAL;
        plan.localVi = exact;
        return plan;
    }

    plan.action = PlanAction::CALL_API;
    plan.requestJson = buildGeminiPayload(plan.normalizedZh, model);
    return plan;
}

std::string TranslatorEngine::parseGeminiText(const std::string& json, std::string& outError) {
    outError.clear();

    // Check top-level error object first
    const size_t errPos = json.find("\"error\"");
    const size_t candPos = json.find("\"candidates\"");
    if (errPos != std::string::npos && (candPos == std::string::npos || errPos < candPos)) {
        const size_t msgKey = json.find("\"message\"", errPos);
        if (msgKey != std::string::npos) {
            size_t colon = json.find(':', msgKey + 9);
            if (colon != std::string::npos) {
                size_t quote = json.find('"', colon + 1);
                if (quote != std::string::npos) {
                    size_t p = quote + 1;
                    readJsonString(json, p, outError);
                }
            }
        }
        if (outError.empty()) outError = "Gemini API error";
        return {};
    }

    const size_t partsPos = (candPos != std::string::npos) ? json.find("\"parts\"", candPos) : std::string::npos;
    if (partsPos == std::string::npos) {
        outError = "Không nhận được văn bản từ Gemini";
        return {};
    }

    std::string combined;
    size_t scan = partsPos + 7;
    while (scan < json.size()) {
        const size_t objStart = json.find('{', scan);
        const size_t arrEnd = json.find(']', scan);
        if (objStart == std::string::npos || (arrEnd != std::string::npos && arrEnd < objStart)) {
            break;
        }

        // Scan single part object balanced by braces (respecting string literals)
        size_t p = objStart + 1;
        int depth = 1;
        bool isThought = false;
        std::string partText;

        while (p < json.size() && depth > 0) {
            char c = json[p];
            if (c == '"') {
                ++p;
                std::string keyOrVal;
                if (!readJsonString(json, p, keyOrVal)) break;

                size_t ws = p;
                while (ws < json.size() && (json[ws] == ' ' || json[ws] == '\n' || json[ws] == '\r' || json[ws] == '\t')) ++ws;
                if (ws < json.size() && json[ws] == ':' && depth == 1) {
                    p = ws + 1;
                    while (p < json.size() && (json[p] == ' ' || json[p] == '\n' || json[p] == '\r' || json[p] == '\t')) ++p;
                    if (keyOrVal == "text" && p < json.size() && json[p] == '"') {
                        ++p;
                        readJsonString(json, p, partText);
                    } else if (keyOrVal == "thought" && json.compare(p, 4, "true") == 0) {
                        isThought = true;
                        p += 4;
                    }
                }
            } else if (c == '{') {
                ++depth;
                ++p;
            } else if (c == '}') {
                --depth;
                ++p;
            } else {
                ++p;
            }
        }

        if (!isThought && !partText.empty()) {
            combined += partText;
        }
        scan = p;
    }

    combined = trimString(combined);
    if (combined.empty()) {
        outError = "Phản hồi dịch rỗng";
    }
    return combined;
}

std::string TranslatorEngine::commitApiResponse(
    const std::string& normalizedZh,
    int httpCode,
    const std::string& responseBody,
    bool& outOk
) {
    outOk = false;
    std::string err;
    std::string vi = parseGeminiText(responseBody, err);

    if (httpCode != 200 || vi.empty()) {
        if (!err.empty()) {
            return "[Lỗi " + std::to_string(httpCode) + "] " + err;
        }
        return "[Lỗi mạng/API HTTP " + std::to_string(httpCode) + "]";
    }

    outOk = true;
    lastDisplayedZh_ = normalizedZh;
    putCache(normalizedZh, vi);

    if (history_.size() >= 2) {
        history_.pop_front();
    }
    history_.emplace_back(normalizedZh, vi);
    return vi;
}

void TranslatorEngine::clearContext() {
    history_.clear();
    lastDisplayedZh_.clear();
}

} // namespace naruto
