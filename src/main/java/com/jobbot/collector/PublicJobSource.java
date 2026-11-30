package com.jobbot.collector;

import com.jobbot.Regions;
import com.jobbot.domain.JobPosting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.StringReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 공공데이터포털 인사혁신처 공공취업정보(나라일터 연계) 목록 API. 공공부문 채용 공고를 가져온다. */
@Component
public class PublicJobSource implements JobSource {

    private static final Logger log = LoggerFactory.getLogger(PublicJobSource.class);

    private static final String ENDPOINT = "https://apis.data.go.kr/1760000/PblJobService/getList";
    private static final String DETAIL_ENDPOINT = "https://apis.data.go.kr/1760000/PblJobService/getItem";
    private static final int MAX_DETAIL_CALLS = 100; // 한 번 수집할 때 상세조회 최대 횟수
    private static final List<String> TYPE_CODES = List.of("e01", "e02", "e03", "e04", "e06");
    private static final Map<String, String> TYPE_LABELS = Map.of(
            "e01", "공개경쟁채용", "e02", "경력경쟁채용", "e03", "계약직",
            "e04", "행정지원인력", "e06", "공모직위");
    // 모집 공고가 아닌 글(합격자 발표, 테스트 글)은 제외한다
    private static final List<String> EXCLUDED_TITLE_WORDS = List.of("합격자", "테스트");
    private static final int PAGE_SIZE = 50;
    private static final int MAX_PAGES = 3;
    private static final int DAYS_AHEAD = 30;
    private static final DateTimeFormatter API_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final String serviceKey;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public PublicJobSource(@Value("${public-job.service-key:}") String serviceKey) {
        this.serviceKey = serviceKey == null ? "" : serviceKey.trim();
    }

    @Override
    public String sourceName() {
        return "PUBLIC_JOB";
    }

    @Override
    public List<JobPosting> fetch(String keyword, String region) {
        if (serviceKey.isBlank()) {
            log.warn("PUBLIC_JOB_SERVICE_KEY가 비어 있어 공공 채용 수집을 건너뜁니다.");
            return List.of();
        }
        LocalDate today = LocalDate.now();
        List<JobPosting> result = new ArrayList<>();
        for (String type : TYPE_CODES) {
            try {
                result.addAll(fetchType(type, keyword, today));
            } catch (Exception e) {
                log.error("공공 채용 수집 실패 (공고유형 {})", type, e);
            }
        }
        if (Regions.ALL_REGIONS.equals(region)) {
            return result;
        }
        return result.stream()
                .filter(p -> p.getRegion() != null && p.getRegion().contains(region))
                .toList();
    }

    @Override
    public void fillDetails(List<JobPosting> postings) {
        if (serviceKey.isBlank()) {
            return;
        }
        int calls = 0;
        for (JobPosting posting : postings) {
            if (calls >= MAX_DETAIL_CALLS) {
                log.warn("상세조회 한도({}회)에 도달해 나머지 {}건은 링크 없이 저장합니다.",
                        MAX_DETAIL_CALLS, postings.size() - calls);
                break;
            }
            calls++;
            try {
                String url = DETAIL_ENDPOINT + "?serviceKey=" + encodeKey(serviceKey)
                        + "&idx=" + URLEncoder.encode(posting.getExternalId(), StandardCharsets.UTF_8);
                Element root = parse(get(url)).getDocumentElement();
                if ("00".equals(text(root, "resultCode"))) {
                    posting.updateUrl(firstLink(root));
                }
            } catch (Exception e) {
                log.warn("상세조회 실패 (idx {}): {}", posting.getExternalId(), e.toString());
            }
        }
    }

    /** link01~03 중 쓸 수 있는 첫 링크 */
    private static String firstLink(Element root) {
        for (String tag : List.of("link01", "link02", "link03")) {
            String link = normalizeLink(text(root, tag));
            if (link != null) {
                return link;
            }
        }
        return null;
    }

    /** 이중 이스케이프(&amp;amp;)를 풀고, https://가 없으면 붙인다. 쓸 수 없는 주소는 null. */
    static String normalizeLink(String raw) {
        if (raw == null) {
            return null;
        }
        String link = raw.trim();
        while (link.contains("&amp;")) {
            link = link.replace("&amp;", "&");
        }
        if (link.isEmpty()) {
            return null;
        }
        if (!link.startsWith("http://") && !link.startsWith("https://")) {
            link = "https://" + link;
        }
        try {
            if (URI.create(link).getHost() == null) {
                return null;
            }
        } catch (IllegalArgumentException e) {
            return null;
        }
        return link.length() > 1000 ? null : link; // 컬럼 길이 한도
    }

    private List<JobPosting> fetchType(String type, String keyword, LocalDate today) throws Exception {
        List<JobPosting> postings = new ArrayList<>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            Element root = parse(call(type, keyword, today, page)).getDocumentElement();

            String code = text(root, "resultCode");
            if (!"00".equals(code)) {
                String detail = code != null ? code + " " + text(root, "resultMsg") : text(root, "errMsg");
                throw new IllegalStateException("API 오류: " + detail);
            }

            NodeList items = root.getElementsByTagName("item");
            for (int i = 0; i < items.getLength(); i++) {
                JobPosting posting = toPosting((Element) items.item(i), type, today);
                if (posting != null) {
                    postings.add(posting);
                }
            }

            int total = parseInt(text(root, "totalCount"));
            if (page * PAGE_SIZE >= total) {
                break;
            }
        }
        return postings;
    }

    private JobPosting toPosting(Element item, String type, LocalDate today) {
        String idx = text(item, "idx");
        String title = text(item, "title");
        if (idx == null || title == null) {
            return null;
        }
        for (String word : EXCLUDED_TITLE_WORDS) {
            if (title.contains(word)) {
                return null;
            }
        }
        LocalDate deadline = parseDate(text(item, "enddate"));
        if (deadline != null && deadline.isBefore(today)) {
            return null; // 이미 마감된 공고
        }
        String jobType = title.contains("인턴") ? "인턴" : TYPE_LABELS.getOrDefault(type, "공공채용");
        return new JobPosting(
                sourceName(), idx, title, text(item, "insttname"), jobType,
                CategoryClassifier.classify(title), AreaCodes.toRegions(text(item, "areacode")),
                deadline, null); // 상세 링크를 얻는 방법이 확인되면 채운다
    }

    private String call(String type, String keyword, LocalDate today, int page) throws Exception {
        StringBuilder url = new StringBuilder(ENDPOINT)
                .append("?serviceKey=").append(encodeKey(serviceKey))
                .append("&pageNo=").append(page)
                .append("&numOfRows=").append(PAGE_SIZE)
                .append("&Pblanc_ty=").append(type)
                .append("&Instt_se=")
                .append("&Sort_order=2") // 최신순
                .append("&Begin_de=").append(today)
                .append("&End_de=").append(today.plusDays(DAYS_AHEAD));
        if (keyword != null && !keyword.isBlank()) {
            url.append("&Kwrd=").append(URLEncoder.encode(keyword, StandardCharsets.UTF_8));
        }
        return get(url.toString());
    }

    private String get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();
        HttpResponse<String> response = http.send(request,
                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }
        return response.body();
    }

    /** 포털의 Encoding 키(이미 %가 들어 있음)는 그대로, Decoding 키는 인코딩해서 쓴다. */
    private static String encodeKey(String key) {
        return key.contains("%") ? key : URLEncoder.encode(key, StandardCharsets.UTF_8);
    }

    private static Document parse(String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
    }

    private static String text(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        if (nodes.getLength() == 0) {
            return null;
        }
        String value = nodes.item(0).getTextContent();
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static LocalDate parseDate(String value) {
        try {
            return value == null ? null : LocalDate.parse(value, API_DATE);
        } catch (Exception e) {
            return null;
        }
    }

    private static int parseInt(String value) {
        try {
            return value == null ? 0 : Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
