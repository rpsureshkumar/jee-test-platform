package in.jeeplatform.backend.health;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

import org.springframework.stereotype.Service;

@Service
public class HealthService {

    private static final int CONNECTION_VALID_TIMEOUT_SECONDS = 2;

    private final DataSource dataSource;

    public HealthService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Reports DOWN rather than throwing, so load balancers get a plain answer. */
    public HealthResponse checkHealth() {
        try (Connection connection = dataSource.getConnection()) {
            boolean databaseReachable = connection.isValid(CONNECTION_VALID_TIMEOUT_SECONDS);
            return new HealthResponse(databaseReachable ? "UP" : "DOWN");
        } catch (SQLException exception) {
            return new HealthResponse("DOWN");
        }
    }
}
