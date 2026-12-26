package in.jeeplatform.backend.question;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** Loads the approved questions when the application starts; problems are logged and never stop startup. */
@Component
@EnableConfigurationProperties(QuestionBankProperties.class)
class QuestionImportOnStartup implements ApplicationRunner {

    private final QuestionBankProperties properties;
    private final QuestionImportService questionImportService;

    QuestionImportOnStartup(QuestionBankProperties properties, QuestionImportService questionImportService) {
        this.properties = properties;
        this.questionImportService = questionImportService;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (properties.importOnStartup()) {
            questionImportService.importAll();
        }
    }
}
