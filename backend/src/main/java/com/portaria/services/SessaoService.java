package com.portaria.services;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.portaria.entities.enums.Perfil;

/**
 * Sessões de quem fez login. No login o funcionário recebe um token aleatório (32 bytes),
 * que o front-end manda em toda chamada ("Authorization: Bearer ...").
 *
 * As sessões ficam na memória do servidor: se o servidor reiniciar, todos entram de novo.
 * Uma sessão termina no que acontecer primeiro:
 *  - logout (botão "Sair");
 *  - 12 horas depois do login (um plantão), mesmo com uso;
 *  - 30 minutos sem uso (inatividade). A atualização automática da tela de Entrada e saída
 *    (a cada 30 s) NÃO conta como uso; senão, quem esquecesse de clicar em "Sair" deixaria a
 *    sessão aberta para o porteiro do turno seguinte no computador compartilhado.
 * Os dois tempos ficam no application.properties; os 30 min também estão na tela (layout/shell).
 */
@Service
public class SessaoService {

    public enum Motivo { DURACAO, INATIVIDADE }

    public record Sessao(Long funcionarioId, String nome, Perfil perfil, boolean trocarSenha,
            Instant expiraEm, Instant ultimoUso) {
    }

    /** Resultado da conferência: a sessão válida, ou o motivo de ela ter acabado (null se o token não existe). */
    public record Conferencia(Sessao sessao, Motivo motivo) {
        public boolean valida() { return sessao != null; }
    }

    private final Duration duracao;
    private final Duration inatividade;
    private final Clock relogio;
    private final SecureRandom aleatorio = new SecureRandom();
    private final Map<String, Sessao> sessoes = new ConcurrentHashMap<>();

    @Autowired
    public SessaoService(@Value("${portaria.sessao.duracao-horas:12}") long horas,
            @Value("${portaria.sessao.inatividade-minutos:30}") long minutos) {
        this(horas, minutos, Clock.systemUTC());
    }

    /** Usado nos testes, com um relógio controlado. */
    SessaoService(long horas, long minutos, Clock relogio) {
        this.duracao = Duration.ofHours(horas);
        this.inatividade = Duration.ofMinutes(minutos);
        this.relogio = relogio;
    }

    public String abrir(Long funcionarioId, String nome, Perfil perfil, boolean trocarSenha) {
        limparExpiradas();
        byte[] bytes = new byte[32];
        aleatorio.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant agora = relogio.instant();
        sessoes.put(token, new Sessao(funcionarioId, nome, perfil, trocarSenha, agora.plus(duracao), agora));
        return token;
    }

    /**
     * Confere o token. Com contaComoUso = true (qualquer ação do funcionário), renova a contagem
     * de inatividade; a atualização automática da tela chama com false.
     */
    public Conferencia conferir(String token, boolean contaComoUso) {
        if (token == null || token.isBlank()) return new Conferencia(null, null);
        Instant agora = relogio.instant();
        Sessao sessao = sessoes.get(token);
        if (sessao == null) return new Conferencia(null, null);
        Motivo motivo = motivoDoFim(sessao, agora);
        if (motivo != null) {
            sessoes.remove(token);
            return new Conferencia(null, motivo);
        }
        if (contaComoUso) {
            // computeIfPresent: se a sessão foi encerrada (logout) neste meio-tempo, ela não volta a existir
            Sessao renovada = sessoes.computeIfPresent(token, (k, s) ->
                    new Sessao(s.funcionarioId(), s.nome(), s.perfil(), s.trocarSenha(), s.expiraEm(), agora));
            if (renovada == null) return new Conferencia(null, null);
            sessao = renovada;
        }
        return new Conferencia(sessao, null);
    }

    /** Devolve a sessão do token, ou vazio se não existir ou tiver terminado (sem contar como uso). */
    public Optional<Sessao> validar(String token) {
        return Optional.ofNullable(conferir(token, false).sessao());
    }

    public void encerrar(String token) {
        if (token != null) sessoes.remove(token);
    }

    /** Ao desativar um funcionário ou mudar o perfil/senha dele, as sessões abertas dele deixam de valer. */
    public void encerrarSessoesDe(Long funcionarioId) {
        sessoes.values().removeIf(s -> s.funcionarioId().equals(funcionarioId));
    }

    private Motivo motivoDoFim(Sessao s, Instant agora) {
        if (agora.isAfter(s.expiraEm())) return Motivo.DURACAO;
        if (agora.isAfter(s.ultimoUso().plus(inatividade))) return Motivo.INATIVIDADE;
        return null;
    }

    private void limparExpiradas() {
        Instant agora = relogio.instant();
        sessoes.values().removeIf(s -> motivoDoFim(s, agora) != null);
    }
}
