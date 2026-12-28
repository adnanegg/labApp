package ma.autovisa.persistence;

import java.util.List;
import java.util.Optional;
import ma.autovisa.domain.Certification;
import ma.autovisa.domain.Inspector;
import ma.autovisa.domain.User;

public interface UserDao {
    Optional<Account> findAccount(String username);
    List<Inspector> inspectors();
    /** Active inspector, with certifications. */
    Optional<Inspector> inspector(int id);
    void insertInspector(String username, String hash, String lastName, String firstName);
    void deactivate(int id);
    void incrementCount(Inspector inspector);
    void saveCertification(Certification certification);
    void removeCertification(Certification certification);

    /** The password hash stays outside the domain: it is only used to sign in. */
    record Account(User user, String hash) { }
}
