package erp.accounts.adapter.crypto;

import erp.accounts.application.PasswordHasher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
class BCryptPasswordHasher implements PasswordHasher {

    private final BCryptPasswordEncoder encoder;
    private final String hashOfNobody;

    BCryptPasswordHasher(@Value("${erp.password-strength}") int strength) {
        this.encoder = new BCryptPasswordEncoder(strength);
        this.hashOfNobody = encoder.encode("nobody");
    }

    @Override
    public String hash(String password) {
        return encoder.encode(password);
    }

    @Override
    public boolean matches(String password, String hashOrNull) {
        var matches = encoder.matches(password, hashOrNull == null ? hashOfNobody : hashOrNull);
        return matches && hashOrNull != null;
    }
}
