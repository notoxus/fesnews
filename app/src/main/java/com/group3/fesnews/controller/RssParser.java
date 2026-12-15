package com.group3.fesnews.controller;

import android.util.Xml;
import android.text.Html;
import com.group3.fesnews.model.CategoryEnum;
import com.group3.fesnews.model.News;
import com.group3.fesnews.model.RssSource;
import org.xmlpull.v1.XmlPullParser;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RssParser {
    private static final Pattern IMG_SRC =
            Pattern.compile("<img[^>]+src\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    // 1. Từ khóa chặn tin nhiễu (đặc biệt cần cho kênh Thời sự)
    private static final List<String> BLACKLIST_KEYWORDS = Arrays.asList(
            "tai nạn", "tử vong", "khởi tố", "bắt tạm giam", "truy nã",
            "cháy nổ", "bão số", "áp thấp nhiệt đới", "xét xử", "ma túy", "cướp giật"
    );

    // 2. Từ khóa neo xác nhận đây là tin về lễ hội / sự kiện
    private static final List<String> EVENT_ANCHORS = Arrays.asList(
            "lễ hội", "festival", "hội chợ", "khai mạc", "bế mạc", "trẩy hội",
            "giỗ tổ", "nhạc hội", "triển lãm", "carnaval", "diễu hành", "hội xuân"
    );

    // 3. Từ khóa phân loại theo 7 CategoryEnum
    private static final Map<CategoryEnum, List<String>> CATEGORY_KEYWORDS = new EnumMap<>(CategoryEnum.class);
    static {
        CATEGORY_KEYWORDS.put(CategoryEnum.TRADITIONAL, Arrays.asList(
                "truyền thống", "làng nghề", "rước kiệu", "hội xuân", "trẩy hội", "hội lim", "đua ghe", "cầu ngư"
        ));
        CATEGORY_KEYWORDS.put(CategoryEnum.SPIRITUAL, Arrays.asList(
                "tâm linh", "giỗ tổ", "dâng hương", "phật đản", "vu lan", "lễ chùa", "đền hùng", "yên tử", "chùa hương"
        ));
        CATEGORY_KEYWORDS.put(CategoryEnum.HISTORICAL, Arrays.asList(
                "lịch sử", "di tích", "kỷ niệm", "chiến thắng", "tri ân", "anh hùng", "cố đô", "điện biên"
        ));
        CATEGORY_KEYWORDS.put(CategoryEnum.TOURISM, Arrays.asList(
                "du lịch", "festival hoa", "pháo hoa", "mùa du lịch", "điểm đến", "carnaval"
        ));
        CATEGORY_KEYWORDS.put(CategoryEnum.FOOD, Arrays.asList(
                "ẩm thực", "lễ hội bánh", "đặc sản", "ocop", "món ngon", "lễ hội cà phê", "lễ hội trái cây"
        ));
        CATEGORY_KEYWORDS.put(CategoryEnum.MUSIC, Arrays.asList(
                "âm nhạc", "nhạc hội", "đại nhạc hội", "concert", "đêm nhạc", "biểu diễn nghệ thuật"
        ));
        CATEGORY_KEYWORDS.put(CategoryEnum.EXHIBITION, Arrays.asList(
                "triển lãm", "trưng bày", "bảo tàng", "không gian văn hóa", "nghệ thuật đương đại", "hội chợ"
        ));
    }

    private static class FilterResult {
        final boolean accepted;
        final CategoryEnum category;

        FilterResult(boolean accepted, CategoryEnum category) {
            this.accepted = accepted;
            this.category = category;
        }
    }

    public List<News> fetchAndParse(RssSource source, int maxItems) throws Exception {
        List<News> newsList = new ArrayList<>();
        URL url = new URL(source.getUrl());
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(6000);
        conn.setRequestProperty("User-Agent", "Fesnews-Android/1.0");

        try (InputStream stream = conn.getInputStream()) {
            XmlPullParser parser = Xml.newPullParser();
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false);
            parser.setInput(stream, null);

            boolean insideItem = false;
            String title = "", link = "", description = "", imageUrl = "", pubDateRaw = "";
            int eventType = parser.getEventType();

            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (Thread.currentThread().isInterrupted()) break;

                if (eventType == XmlPullParser.START_TAG) {
                    String tag = parser.getName();
                    if ("item".equalsIgnoreCase(tag)) {
                        insideItem = true;
                        title = "";
                        link = "";
                        description = "";
                        imageUrl = "";
                        pubDateRaw = "";
                    } else if (insideItem) {
                        if ("title".equalsIgnoreCase(tag)) {
                            title = decodeHtml(parser.nextText());
                        } else if ("link".equalsIgnoreCase(tag)) {
                            link = parser.nextText().trim();
                        } else if ("pubDate".equalsIgnoreCase(tag)) {
                            pubDateRaw = parser.nextText().trim();
                        } else if ("description".equalsIgnoreCase(tag)) {
                            String raw = parser.nextText();
                            if (imageUrl.isEmpty()) imageUrl = extractImage(raw);
                            description = decodeHtml(raw);
                        } else if ("enclosure".equalsIgnoreCase(tag) || "media:content".equalsIgnoreCase(tag)) {
                            String u = parser.getAttributeValue(null, "url");
                            if (u != null && !u.isEmpty() && imageUrl.isEmpty()) imageUrl = u;
                        }
                    }
                } else if (eventType == XmlPullParser.END_TAG && "item".equalsIgnoreCase(parser.getName())) {
                    insideItem = false;
                    if (!title.isEmpty()) {
                        FilterResult eval = evaluateArticle(title, description, source.isStrictFilter());
                        if (eval.accepted) {
                            News item = new News(
                                    stableId(link.isEmpty() ? title : link),
                                    "",
                                    title,
                                    description,
                                    link,
                                    imageUrl,
                                    source.getName(),
                                    parsePubDate(pubDateRaw),
                                    News.STATUS_PENDING
                            );
                            if (eval.category != null) {
                                item.setSuggestedCategory(eval.category.name());
                            }
                            newsList.add(item);
                        }
                    }
                    if (newsList.size() >= maxItems) break;
                }
                eventType = parser.next();
            }
        } finally {
            conn.disconnect();
        }
        return newsList;
    }

    private FilterResult evaluateArticle(String title, String summary, boolean strict) {
        String titleLower = title.toLowerCase(Locale.ROOT);
        String fullLower = titleLower + " " + summary.toLowerCase(Locale.ROOT);

        boolean hasEventAnchorInTitle = false;
        for (String anchor : EVENT_ANCHORS) {
            if (titleLower.contains(anchor)) {
                hasEventAnchorInTitle = true;
                break;
            }
        }
        // General/current-affairs feeds mention exhibitions in summaries frequently.
        // For strict sources, require the headline itself to describe an event.
        if (strict && !hasEventAnchorInTitle) {
            return new FilterResult(false, null);
        }

        // Bước 1: Chặn tin nhiễu trên tiêu đề
        for (String bad : BLACKLIST_KEYWORDS) {
            if (titleLower.contains(bad)) {
                return new FilterResult(false, null);
            }
        }

        // Bước 2: Chấm điểm từ khóa neo sự kiện
        int anchorScore = 0;
        for (String anchor : EVENT_ANCHORS) {
            if (titleLower.contains(anchor)) {
                anchorScore += 3;
            } else if (fullLower.contains(anchor)) {
                anchorScore += 1;
            }
        }

        // Bước 3: Chấm điểm theo từng CategoryEnum
        CategoryEnum bestCat = null;
        int bestCatScore = 0;
        for (Map.Entry<CategoryEnum, List<String>> entry : CATEGORY_KEYWORDS.entrySet()) {
            int score = 0;
            for (String kw : entry.getValue()) {
                if (titleLower.contains(kw)) {
                    score += 2;
                } else if (fullLower.contains(kw)) {
                    score += 1;
                }
            }
            if (score > bestCatScore) {
                bestCatScore = score;
                bestCat = entry.getKey();
            }
        }

        int totalScore = anchorScore + bestCatScore;
        int threshold = strict ? 4 : 2;
        return new FilterResult(totalScore >= threshold, bestCat);
    }

    private long parsePubDate(String raw) {
        if (raw == null || raw.isEmpty()) return System.currentTimeMillis();
        String[] patterns = {
                "EEE, dd MMM yy HH:mm:ss Z",
                "EEE, dd MMM yy HH:mm:ss z",
                "EEE, dd MMM yyyy HH:mm:ss Z",
                "EEE, dd MMM yyyy HH:mm:ss z"
        };
        for (String p : patterns) {
            try {
                SimpleDateFormat formatter = new SimpleDateFormat(p, Locale.ENGLISH);
                formatter.setLenient(false);
                Date d = formatter.parse(raw);
                if (d != null) return d.getTime();
            } catch (Exception ignored) {}
        }
        return System.currentTimeMillis();
    }

    private String decodeHtml(String value) {
        if (value == null || value.isEmpty()) return "";
        return Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString().trim();
    }

    private String extractImage(String html) {
        if (html == null) return "";
        Matcher m = IMG_SRC.matcher(html);
        return m.find() ? m.group(1) : "";
    }

    private String stableId(String seed) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] d = md.digest(seed.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("rss_");
            for (int i = 0; i < 10; i++) sb.append(String.format("%02x", d[i]));
            return sb.toString();
        } catch (Exception e) {
            return "rss_" + Integer.toHexString(seed.hashCode());
        }
    }
}
