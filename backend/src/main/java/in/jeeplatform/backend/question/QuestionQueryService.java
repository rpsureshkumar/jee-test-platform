package in.jeeplatform.backend.question;

import org.springframework.stereotype.Service;

@Service
public class QuestionQueryService {

    static final int PAGE_SIZE = 20;

    private final QuestionQueryRepository questionQueryRepository;

    QuestionQueryService(QuestionQueryRepository questionQueryRepository) {
        this.questionQueryRepository = questionQueryRepository;
    }

    /** Pages are numbered from 1. */
    public QuestionPageResponse findPage(QuestionFilter filter, int page) {
        long total = questionQueryRepository.count(filter);
        var questions = questionQueryRepository.findPage(filter, PAGE_SIZE, (page - 1) * PAGE_SIZE);
        var chapterCounts = questionQueryRepository.countByChapter(filter.withoutChapter());
        return new QuestionPageResponse(questions, page, PAGE_SIZE, total, chapterCounts);
    }

    public QuestionDetailResponse findDetail(long id) {
        return questionQueryRepository.findDetail(id).orElseThrow(QuestionNotFoundException::new);
    }
}
