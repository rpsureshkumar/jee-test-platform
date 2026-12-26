package in.jeeplatform.backend.student;

import java.security.SecureRandom;

import org.springframework.stereotype.Component;

@Component
class TemporaryPasswordGenerator {

    // Letters and digits that are hard to confuse when read out or copied by hand.
    private static final String ALPHABET = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int LENGTH = 12;

    private final SecureRandom random = new SecureRandom();

    String generate() {
        StringBuilder password = new StringBuilder(LENGTH);
        for (int position = 0; position < LENGTH; position++) {
            password.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return password.toString();
    }
}
