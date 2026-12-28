package br.com.agrotrace.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * @param secret       chave que assina as sessões, igual nos três serviços
 * @param secureCookie só envia os cookies por HTTPS ou em localhost
 */
@ConfigurationProperties("agrotrace.auth")
public record AuthProperties(String secret, @DefaultValue("true") boolean secureCookie) {
}
