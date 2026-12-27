package in.jeeplatform.backend.question;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Where the question bank is read from and whether it is imported when the application starts. */
@ConfigurationProperties(prefix = "app.question-bank")
public record QuestionBankProperties(@DefaultValue("question-bank") String path,
        @DefaultValue("true") boolean importOnStartup) {
}
