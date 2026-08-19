package com.example.blog.config;

import com.example.blog.model.ArticleCollection;
import com.example.blog.model.User;
import com.example.blog.model.enums.Role;
import com.example.blog.repository.ArticleCollectionRepository;
import com.example.blog.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final ArticleCollectionRepository articleCollectionRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            ArticleCollectionRepository articleCollectionRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.admin.username}") String adminUsername,
            @Value("${app.admin.email}") String adminEmail,
            @Value("${app.admin.password}") String adminPassword) {
        this.userRepository = userRepository;
        this.articleCollectionRepository = articleCollectionRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.existsByRole(Role.ADMIN)) {
            return;
        }
        if (userRepository.existsByUsername(adminUsername) || userRepository.existsByEmail(adminEmail)) {
            log.warn("No ADMIN account exists, but the configured bootstrap username/email ('{}') is already "
                    + "taken by a non-admin account. Promote an existing user to ADMIN manually.", adminUsername);
            return;
        }

        User admin = new User();
        admin.setUsername(adminUsername);
        admin.setEmail(adminEmail);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        userRepository.save(admin);

        ArticleCollection favorites = new ArticleCollection();
        favorites.setName("Favorites");
        favorites.setDefault(true);
        favorites.setUser(admin);
        articleCollectionRepository.save(favorites);

        log.warn("Bootstrap ADMIN account created: username='{}'. Change ADMIN_PASSWORD before deploying.", adminUsername);
    }
}
