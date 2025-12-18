package cs209a.stackoverflow.controller;

import cs209a.stackoverflow.service.AnalysisService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/analysis")
@CrossOrigin // 允许跨域，方便调试
public class AnalysisController {

    @Autowired
    private AnalysisService analysisService;

    // 1. 获取话题趋势数据
    @GetMapping("/trends")
    public Map<String, Object> getTopicTrends(@RequestParam(value = "tag", required = false) String tag) {
        return analysisService.analyzeTopicTrends(tag);
    }

    // 2. 获取话题共现数据
    @GetMapping("/cooccurrence")
    public Map<String, Object> getCoOccurrence(@RequestParam(defaultValue = "10") int topN) {
        return analysisService.analyzeCoOccurrence(topN);
    }

    // 3. 获取多线程常见陷阱
    @GetMapping("/pitfalls")
    public Map<String, Object> getMultithreadingPitfalls(@RequestParam(defaultValue = "5") int topN) {
        return analysisService.analyzePitfalls(topN);
    }

    // 4. 获取难易问题对比分析
    @GetMapping("/solvability")
    public Map<String, Object> getSolvabilityFactors() {
        return analysisService.analyzeSolvability();
    }
}