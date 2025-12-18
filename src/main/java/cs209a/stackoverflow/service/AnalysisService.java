package cs209a.stackoverflow.service;

import cs209a.stackoverflow.model.StackQuestion;
import cs209a.stackoverflow.repository.QuestionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AnalysisService {

    @Autowired
    private QuestionRepository questionRepository;

    /**
     * 任务 1: Topic Trends
     * 逻辑:
     * 1. 如果 specificTag 为空，统计所有问题的年份分布。
     * 2. 如果 specificTag 不为空，先过滤出包含该 tag 的问题，再统计年份分布。
     * 3. 将时间戳(秒)转换为年份。
     */
    public Map<String, Object> analyzeTopicTrends(String specificTag) {
        List<StackQuestion> questions = questionRepository.findAll();

        // 1. 创建流并应用过滤逻辑
        Stream<StackQuestion> stream = questions.stream();

        if (specificTag != null && !specificTag.isBlank()) {
            // 注意: Stack Overflow 的 tag 通常是全小写的，建议转小写匹配
            String target = specificTag.trim().toLowerCase();
            stream = stream.filter(q -> q.getTags() != null && q.getTags().contains(target));
        }

        // 2. 核心分析: 按年份分组计数
        // creationDate 是秒级时间戳，需要转换
        Map<Integer, Long> yearCounts = stream.collect(Collectors.groupingBy(
                q -> Instant.ofEpochSecond(q.getCreationDate())
                        .atZone(ZoneId.systemDefault())
                        .getYear(),
                Collectors.counting()
        ));

        // 3. 整理结果：为了让图表X轴按顺序显示，需要按年份排序
        List<String> years = yearCounts.keySet().stream()
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.toList());

        List<Long> counts = yearCounts.keySet().stream()
                .sorted()
                .map(yearCounts::get)
                .collect(Collectors.toList());

        // 4. 封装返回
        Map<String, Object> result = new HashMap<>();
        result.put("labels", years); // X轴：年份
        result.put("values", counts); // Y轴：数量
        // 返回当前查询的 tag 名字，用于前端显示标题，如果没查就是 "All Questions"
        result.put("title", (specificTag == null || specificTag.isBlank()) ? "All Questions" : specificTag);

        return result;
    }

    /**
     * 任务 2: Co-occurrence
     * 逻辑:
     * 1. 遍历所有问题，获取 Tags。
     * 2. (可选) 移除 "java" 标签，因为它在当前数据集中是 100% 出现的，会干扰分析。
     * 3. 对剩余 Tags 进行排序，并两两组合生成 Key (如 "maven - spring-boot")。
     * 4. 统计频率并排序。
     */
    public Map<String, Object> analyzeCoOccurrence(int topN) {
        List<StackQuestion> questions = questionRepository.findAll();

        // 存储 "TagA - TagB" -> 出现次数
        Map<String, Integer> pairCounts = new HashMap<>();

        for (StackQuestion q : questions) {
            List<String> tags = q.getTags();
            if (tags == null || tags.size() < 2) continue; // 只有一个标签无法组成对

            // 复制一份 list 以免修改原数据
            List<String> sortedTags = new ArrayList<>(tags);

            // 【优化技巧】移除 "java" 标签
            // 解释：因为我们只爬取了 java 标签的数据，它会出现在每个 pair 里 (如 java-spring, java-list)。
            // 移除它能让我们看到更深层的子话题关联 (如 spring-maven)。
            // 如果你想保留 java，请注释掉下面这行。
            sortedTags.removeIf(t -> t.equalsIgnoreCase("java"));

            // 排序：确保 "spring, maven" 和 "maven, spring" 都会变成 "maven - spring"
            Collections.sort(sortedTags);

            // 双重循环生成不重复的配对
            for (int i = 0; i < sortedTags.size(); i++) {
                for (int j = i + 1; j < sortedTags.size(); j++) {
                    String tag1 = sortedTags.get(i);
                    String tag2 = sortedTags.get(j);

                    // 构造唯一的 Key
                    String key = tag1 + " & " + tag2;

                    // 计数 +1
                    pairCounts.put(key, pairCounts.getOrDefault(key, 0) + 1);
                }
            }
        }

        // Stream 流操作：按 Value (次数) 降序排序 -> 取前 N 个
        List<Map.Entry<String, Integer>> topPairs = pairCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(topN)
                .collect(Collectors.toList());

        // 拆分 Key 和 Value 以符合前端 ECharts 的要求
        List<String> categories = topPairs.stream().map(Map.Entry::getKey).collect(Collectors.toList());
        List<Integer> data = topPairs.stream().map(Map.Entry::getValue).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("categories", categories); // x轴: 话题对
        result.put("data", data);             // y轴: 频率
        return result;
    }

    /**
     * 任务 3: Common Pitfalls in Multithreading
     * 逻辑:
     * 1. 预定义常见的并发错误模式 (Regex)。
     * 2. 筛选出与多线程相关的问题 (通过 Tag 初筛)。
     * 3. 扫描问题的 Title 和 Body，统计每个错误模式出现的次数。
     */
    public Map<String, Object> analyzePitfalls(int topN) {
        List<StackQuestion> questions = questionRepository.findAll();

        // 1. 定义多线程相关的 Tag，用于初筛范围 (避免在无关话题中匹配到关键词)
        Set<String> threadTags = Set.of(
                "multithreading", "concurrency", "thread", "synchronized",
                "java.util.concurrent", "executor", "parallel-processing", "runnable"
        );

        // 2. 定义常见陷阱的正则规则 (Pitfall Patterns)
        // Key: 展示给用户的错误名称
        // Value: 用于在文本中搜索的正则表达式 (忽略大小写)
        Map<String, Pattern> patterns = new HashMap<>();
        // 常见异常
        patterns.put("ConcurrentModificationException", Pattern.compile("ConcurrentModificationException", Pattern.CASE_INSENSITIVE));
        patterns.put("InterruptedException", Pattern.compile("InterruptedException", Pattern.CASE_INSENSITIVE));
        patterns.put("IllegalMonitorStateException", Pattern.compile("IllegalMonitorStateException", Pattern.CASE_INSENSITIVE));
        // 常见概念错误
        patterns.put("Deadlock", Pattern.compile("\\bdeadlock", Pattern.CASE_INSENSITIVE));
        patterns.put("Race Condition", Pattern.compile("\\brace condition", Pattern.CASE_INSENSITIVE));
        patterns.put("NullPointerException (in Threads)", Pattern.compile("NullPointerException", Pattern.CASE_INSENSITIVE)); // 空指针在多线程中也常见
        patterns.put("Thread Safety", Pattern.compile("thread safe|thread-safe|not safe", Pattern.CASE_INSENSITIVE));
        patterns.put("Memory Leak", Pattern.compile("memory leak|out of memory", Pattern.CASE_INSENSITIVE));
        patterns.put("Blocking / Hangs", Pattern.compile("\\bblock|\\bhangs|frozen", Pattern.CASE_INSENSITIVE));
        patterns.put("Synchronization Issue", Pattern.compile("synchronized|lock", Pattern.CASE_INSENSITIVE));

        // 用于统计计数
        Map<String, Integer> pitfallCounts = new HashMap<>();
        // 初始化计数器
        patterns.keySet().forEach(k -> pitfallCounts.put(k, 0));

        // 3. 开始分析
        for (StackQuestion q : questions) {
            // Step A: 只有当问题确实与多线程有关时才分析
            // 检查该问题的 tags 是否包含 threadTags 中的任意一个
            boolean isThreadRelated = q.getTags() != null && q.getTags().stream()
                    .anyMatch(t -> threadTags.contains(t.toLowerCase()));

            if (!isThreadRelated) {
                continue;
            }

            // Step B: 准备分析文本 (标题 + 正文)
            String content = (q.getTitle() + " " + q.getBody()).toLowerCase();

            // Step C: 遍历正则进行匹配
            for (Map.Entry<String, Pattern> entry : patterns.entrySet()) {
                String pitfallName = entry.getKey();
                Matcher matcher = entry.getValue().matcher(content);

                // 如果在文中找到了这个错误
                if (matcher.find()) {
                    pitfallCounts.put(pitfallName, pitfallCounts.get(pitfallName) + 1);
                }
            }
        }

        // 4. 排序并取 Top N
        List<Map.Entry<String, Integer>> topPitfalls = pitfallCounts.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .filter(e -> e.getValue() > 0) // 过滤掉一次都没出现的
                .limit(topN)
                .collect(Collectors.toList());

        // 5. 格式化数据给前端 (ECharts Pie Chart or Bar Chart)
        List<String> categories = topPitfalls.stream().map(Map.Entry::getKey).collect(Collectors.toList());
        List<Integer> data = topPitfalls.stream().map(Map.Entry::getValue).collect(Collectors.toList());

        Map<String, Object> result = new HashMap<>();
        result.put("categories", categories);
        result.put("data", data);

        return result;
    }

    /**
     * 任务 4: Solvable vs. Hard-to-Solve
     * 定义:
     * - Solvable: isAnswered = true (SO API 定义为有采纳答案或多票答案)
     * - Hard-to-Solve: isAnswered = false 且 创建时间 > 7天 (排除掉刚刚提问还没来得及回答的新问题)
     */
    public Map<String, Object> analyzeSolvability() {
        List<StackQuestion> questions = questionRepository.findAll();

        // 定义时间阈值：7天 (单位：秒)
        // 只有超过这个时间没解决的，才算 "Hard"
        long currentTime = java.time.Instant.now().getEpochSecond();
        long gap = 7 * 24 * 3600;

        // 1. 筛选 Solvable 组
        List<StackQuestion> solvableList = questions.stream()
                .filter(this::isEffectivelySolved) // <--- 使用下面的辅助方法
                .collect(Collectors.toList());

        // 2. 筛选 Hard-to-Solve 组 (未解决 且 是老问题)
        List<StackQuestion> hardList = questions.stream()
                .filter(q -> !isEffectivelySolved(q) && (currentTime - q.getCreationDate() > gap))
                .collect(Collectors.toList());

        // 3. 定义计算函数 (处理除以0的情况)
        // 计算包含 Code Snippet 的比例
        double solvableCodeRate = calculateCodeRate(solvableList);
        double hardCodeRate = calculateCodeRate(hardList);

        // 计算平均 Tag 数量
        double solvableTags = calculateAvgTags(solvableList);
        double hardTags = calculateAvgTags(hardList);

        // 计算平均 Body 长度
        double solvableLen = calculateAvgLength(solvableList);
        double hardLen = calculateAvgLength(hardList);

        double solvableScore = calculateAvgScore(solvableList);
        double hardScore = calculateAvgScore(hardList);

        double solvableViews = calculateAvgViews(solvableList);
        double hardViews = calculateAvgViews(hardList);

        double solvableTitle = calculateAvgTitleLength(solvableList);
        double hardTitle = calculateAvgTitleLength(hardList);
        // 4. 封装结果
        // 注意：顺序要和前端 ECharts 的 indicator 顺序一致
        Map<String, Object> result = new HashMap<>();

        // 我们不需要传 categories 名字了，前端写死即可，只传两组数据数组
        // 顺序: [CodeRate, Tags, Length, Score, Views, Title]
        result.put("solvableData", Arrays.asList(
                solvableCodeRate, solvableTags, solvableLen, solvableScore, solvableViews, solvableTitle
        ));

        result.put("hardData", Arrays.asList(
                hardCodeRate, hardTags, hardLen, hardScore, hardViews, hardTitle
        ));

        System.out.println("Solvable: " + solvableList.size() + ", Hard: " + hardList.size());
        return result;
    }

    // --- 辅助方法 ---
    private double calculateAvgScore(List<StackQuestion> list) {
        if (list.isEmpty()) return 0.0;
        double avg = list.stream().mapToInt(StackQuestion::getScore).average().orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private double calculateAvgViews(List<StackQuestion> list) {
        if (list.isEmpty()) return 0.0;
        double avg = list.stream().mapToInt(StackQuestion::getViewCount).average().orElse(0);
        return Math.round(avg); // 浏览量通常较大，取整即可
    }

    private double calculateAvgTitleLength(List<StackQuestion> list) {
        if (list.isEmpty()) return 0.0;
        double avg = list.stream()
                .mapToInt(q -> q.getTitle() == null ? 0 : q.getTitle().length())
                .average().orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private boolean isEffectivelySolved(StackQuestion q) {
        // 方式 A (最简单): 只要回答数大于 0 就算解决
        // return q.getAnswerCount() > 0;

        // 方式 B (更严谨): 检查关联的 answer 列表
        // 如果 answers 列表不为空，且其中有 (被采纳的 OR 分数>0的)，才算解决
        if (q.getAnswers() == null || q.getAnswers().isEmpty()) {
            return false;
        }
        // 由于你的 StackAnswer 实体里存了 isAccepted，我们可以用它
        return q.getAnswers().stream()
                .anyMatch(a -> a.isAccepted() || a.getScore() > 0);
    }

    private double calculateCodeRate(List<StackQuestion> list) {
        if (list.isEmpty()) return 0.0;
        long count = list.stream()
                .filter(q -> (q.getBody() != null) && (q.getBody().contains("<code>") || q.getBody().contains("<pre>")))
                .count();
        // 保留一位小数
        return Math.round(count * 1000.0 / list.size()) / 10.0;
    }

    private double calculateAvgTags(List<StackQuestion> list) {
        if (list.isEmpty()) return 0.0;
        double avg = list.stream()
                .mapToInt(q -> q.getTags() == null ? 0 : q.getTags().size())
                .average().orElse(0);
        return Math.round(avg * 10.0) / 10.0;
    }

    private double calculateAvgLength(List<StackQuestion> list) {
        if (list.isEmpty()) return 0.0;
        double avg = list.stream()
                .mapToInt(q -> q.getBody() == null ? 0 : q.getBody().length())
                .average().orElse(0);
        return Math.round(avg);
    }
}