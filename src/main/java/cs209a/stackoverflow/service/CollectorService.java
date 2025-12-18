package cs209a.stackoverflow.service;

import cs209a.stackoverflow.dto.StackResponseDto;

import cs209a.stackoverflow.model.StackAnswer;
import cs209a.stackoverflow.model.StackComment;
import cs209a.stackoverflow.model.StackQuestion;
import cs209a.stackoverflow.repository.QuestionRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

@Service
// 使用 CommandLineRunner 接口，确保 Spring Boot 启动后立即执行这个离线任务 [cite: 28]
public class CollectorService implements CommandLineRunner {

    @Autowired
    private QuestionRepository questionRepository; // 注入你已创建的 Repository

    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient client = HttpClient.newHttpClient();

    // 警告：设为 true 会在启动时开始爬取。收集完后请设为 false [cite: 28]
    private boolean ENABLE_CRAWLING = false;

    // TODO: 替换为你在 Stack API 文档页生成的 filter（必须包含 body, answers, comments）
    private final String API_FILTER = "!*Mg4PjfnuDQ(rnzL";//"!6WPIompltP.f0";

    @Override
    public void run(String... args) {
        if (ENABLE_CRAWLING) {
            collectData();
            // 在实际运行收集并验证数据后，请将 ENABLE_CRAWLING 设为 false，以免每次启动都重复收集。
            // ENABLE_CRAWLING = false;
        }
    }

//    private void collectData() {
//        //System.out.println(">>> 正在启动离线数据收集 (目标: 至少 1000 个 Java 线程)...");
//
//        int pages = 10; // 收集 10 页 * 100 条 = 1000 条
//
//        for (int i = 11; i <= 21; i++) {
//            try {
//                // 构造 URL: java 标签，activity 排序，包含 body 和 answers/comments
//                String url = String.format(
//                        "https://api.stackexchange.com/2.3/questions?page=%d&pagesize=100&order=desc&sort=activity&tagged=java&site=stackoverflow&filter=%s",
//                        i, API_FILTER
//                );
//
//                HttpRequest request = HttpRequest.newBuilder()
//                        .uri(URI.create(url))
//                        .header("Accept-Encoding", "gzip")
//                        .GET()
//                        .build();
//
//                HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
//
//                // GZIP 解压处理
//                InputStream stream = response.body();
//                if ("gzip".equalsIgnoreCase(response.headers().firstValue("Content-Encoding").orElse(""))) {
//                    stream = new GZIPInputStream(stream);
//                }
//
//                // JSON 解析到 DTO
//                StackResponseDto dto = mapper.readValue(stream, StackResponseDto.class);
//
//                if (dto.getItems() != null) {
//                    List<StackQuestion> entities = new ArrayList<>();
//
//                    for (StackResponseDto.Item item : dto.getItems()) {
//                        StackQuestion q = new StackQuestion();
//                        // 1. 映射 Question 字段
//                        q.setQuestionId(item.getQuestion_id());
//                        q.setTitle(item.getTitle());
//                        q.setBody(item.getBody()); // 必须包含 body 进行后续分析 [cite: 61]
//                        q.setAnswerCount(item.getAnswer_count());
//                        q.setScore(item.getScore());
//                        q.setViewCount(item.getView_count());
//                        q.setCreationDate(item.getCreation_date());
//                        q.setClosedDate(item.getClosed_date());
//                        q.setClosedReason(item.getClosed_reason());
//                        q.setLink(item.getLink());
//                        q.setTags(item.getTags());
//                        q.setAnswered(item.is_answered());
//
//                        // 2. 映射 Answers
//                        List<StackAnswer> answers = new ArrayList<>();
//                        if (item.getAnswers() != null) {
//                            item.getAnswers().forEach(ansItem -> {
//                                StackAnswer ans = new StackAnswer();
//                                ans.setAnswerId(ansItem.getAnswer_id());
//                                ans.setBody(ansItem.getBody());
//                                ans.setScore(ansItem.getScore());
//                                ans.setAccepted(ansItem.is_accepted());
//                                ans.setCreationDate(ansItem.getCreation_date());
//                                ans.setQuestion(q); // 设置反向关联
//                                answers.add(ans);
//                            });
//                        }
//                        q.setAnswers(answers);
//
//                        // 3. 映射 Comments (类似 Answers)
//                        List<StackComment> comments = new ArrayList<>();
//                        if (item.getComments() != null) {
//                            item.getComments().forEach(comItem -> {
//                                StackComment com = new StackComment();
//                                com.setCommentId(comItem.getComment_id());
//                                com.setBody(comItem.getBody());
//                                com.setCreationDate(comItem.getCreation_date());
//                                com.setQuestion(q); // 设置反向关联
//                                comments.add(com);
//                            });
//                        }
//                        q.setComments(comments);
//
//                        entities.add(q);
//                    }
//
//                    // 4. 使用 JPA Repository 批量保存 (级联保存 Answers 和 Comments)
//                    questionRepository.saveAll(entities);
//                    System.out.println("已保存第 " + i + " 页数据，共 " + entities.size() + " 个线程");
//                }
//
//                // 5. 遵守速率限制 (Rate Limits) [cite: 22]
//                if (dto.getBackoff() > 0) {
//                    Thread.sleep(dto.getBackoff() * 1000L);
//                } else {
//                    Thread.sleep(2000); // 默认休眠
//                }
//
//            } catch (Exception e) {
//                System.err.println("爬取第 " + i + " 页失败: " + e.getMessage());
//                // 遇到不稳定连接或错误时休眠更久 [cite: 24]
//                try { Thread.sleep(5000); } catch (InterruptedException ignore) {}
//            }
//        }
//        System.out.println(">>> 离线数据收集完成。请在 PostgreSQL 数据库中验证数据量。");
//    }

    private void collectData() {
        System.out.println(">>> 启动分层采样采集 (Stratified Sampling)...");

        // 设定我们要采集的年份范围：过去 5 年
        int startYear = 2021;
        int endYear = 2025;
        int pagesPerYear = 4; // 每年抓 4 页 * 100 条 = 400 条

        // 清空旧数据（可选，取决于你想不想保留之前的）
        // questionRepository.deleteAll();

        for (int year = startYear; year <= endYear; year++) {
            // 构造该年的起止时间戳 (Unix Epoch Seconds)
            long fromDate = LocalDate.of(year, 1, 1).atStartOfDay(ZoneId.systemDefault()).toEpochSecond();
            long toDate = LocalDate.of(year, 12, 31).atStartOfDay(ZoneId.systemDefault()).toEpochSecond();

            System.out.println("正在采集 " + year + " 年的数据...");

            for (int page = 1; page <= pagesPerYear; page++) {
                try {
                    // 注意：这里改用了 sort=votes (按票数高) 或者 creation (按创建时间)
                    // 推荐使用 'votes'，这样能保证抓到当年最经典的问题，而不是随机的
                    String url = String.format(
                            "https://api.stackexchange.com/2.3/questions?" +
                                    "page=%d&pagesize=100&order=desc&sort=votes" + // 改为按票数排序
                                    "&tagged=java&site=stackoverflow" +
                                    "&fromdate=%d&todate=%d" + // 增加时间范围限制
                                    "&filter=%s",
                            page, fromDate, toDate, API_FILTER
                    );

                    // ... (发送请求、解压、解析 JSON 的代码与之前完全一致) ...
                    HttpRequest request = HttpRequest.newBuilder().uri(URI.create(url))
                            .header("Accept-Encoding", "gzip").GET().build();
                    HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());

                    // GZIP 解压
                    InputStream stream = response.body();
                    if ("gzip".equalsIgnoreCase(response.headers().firstValue("Content-Encoding").orElse(""))) {
                        stream = new GZIPInputStream(stream);
                    }

                    StackResponseDto dto = mapper.readValue(stream, StackResponseDto.class);

                    if (dto.getItems() != null) {
                        List<StackQuestion> entities = new ArrayList<>();

                        for (StackResponseDto.Item item : dto.getItems()) {
                            StackQuestion q = new StackQuestion();
                            // 1. 映射 Question 字段
                            q.setQuestionId(item.getQuestion_id());
                            q.setTitle(item.getTitle());
                            q.setBody(item.getBody()); // 必须包含 body 进行后续分析 [cite: 61]
                            q.setAnswerCount(item.getAnswer_count());
                            q.setScore(item.getScore());
                            q.setViewCount(item.getView_count());
                            q.setCreationDate(item.getCreation_date());
                            q.setClosedDate(item.getClosed_date());
                            q.setClosedReason(item.getClosed_reason());
                            q.setLink(item.getLink());
                            q.setTags(item.getTags());
                            q.setAnswered(item.is_answered());

                            // 2. 映射 Answers
                            List<StackAnswer> answers = new ArrayList<>();
                            if (item.getAnswers() != null) {
                                item.getAnswers().forEach(ansItem -> {
                                    StackAnswer ans = new StackAnswer();
                                    ans.setAnswerId(ansItem.getAnswer_id());
                                    ans.setBody(ansItem.getBody());
                                    ans.setScore(ansItem.getScore());
                                    ans.setAccepted(ansItem.is_accepted());
                                    ans.setCreationDate(ansItem.getCreation_date());
                                    ans.setQuestion(q); // 设置反向关联
                                    answers.add(ans);
                                });
                            }
                            q.setAnswers(answers);

                            // 3. 映射 Comments (类似 Answers)
                            List<StackComment> comments = new ArrayList<>();
                            if (item.getComments() != null) {
                                item.getComments().forEach(comItem -> {
                                    StackComment com = new StackComment();
                                    com.setCommentId(comItem.getComment_id());
                                    com.setBody(comItem.getBody());
                                    com.setCreationDate(comItem.getCreation_date());
                                    com.setQuestion(q); // 设置反向关联
                                    comments.add(com);
                                });
                            }
                            q.setComments(comments);

                            entities.add(q);
                        }

                        // 4. 使用 JPA Repository 批量保存 (级联保存 Answers 和 Comments)
                        questionRepository.saveAll(entities);
                        System.out.println("已保存第 " + page + " 页数据，共 " + entities.size() + " 个线程");
                    }

                    // 避让限流
                    long sleepTime = dto.getBackoff() > 0 ? dto.getBackoff() * 1000L : 2000L;
                    Thread.sleep(sleepTime);

                } catch (Exception e) {
                    System.err.println("采集 " + year + " 年第 " + page + " 页失败: " + e.getMessage());
                }
            }
        }
        System.out.println(">>> 分层采集完成。");
    }
}