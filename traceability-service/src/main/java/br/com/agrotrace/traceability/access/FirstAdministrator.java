package br.com.agrotrace.traceability.access;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Cria o administrador na primeira subida, antes de o serviço aceitar requisições. Depois as variáveis são ignoradas. */
@Component
class FirstAdministrator implements SmartInitializingSingleton {

    private static final int MIN_PASSWORD_LENGTH = 12;

    private final AccountService service;
    private final UserAccountRepository accounts;
    private final String username;
    private final String password;

    FirstAdministrator(AccountService service, UserAccountRepository accounts,
                       @Value("${agrotrace.auth.admin-username}") String username,
                       @Value("${agrotrace.auth.admin-password}") String password) {
        this.service = service;
        this.accounts = accounts;
        this.username = username;
        this.password = password;
    }

    @Override
    public void afterSingletonsInstantiated() {
        if (accounts.count() > 0) {
            return;
        }
        if (!username.matches(AccessController.USERNAME) || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalStateException("ADMIN_USERNAME deve usar letras minúsculas, números, ponto, hífen ou "
                    + "sublinhado, e ADMIN_PASSWORD deve ter pelo menos " + MIN_PASSWORD_LENGTH + " caracteres");
        }
        service.create(username, password, UserAccount.Role.ADMIN);
    }
}
