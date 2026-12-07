package com.portaria.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import com.portaria.entities.enums.Perfil;
import com.portaria.exceptions.ForbiddenException;
import com.portaria.exceptions.UnauthorizedException;
import com.portaria.services.SessaoService;
import com.portaria.services.SessaoService.Conferencia;
import com.portaria.services.SessaoService.Motivo;
import com.portaria.services.SessaoService.Sessao;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Toda chamada à API (menos login, logout e status) precisa do token recebido no login.
 * A tela de funcionários (/api/funcionarios) é só para administrador.
 * Com senha provisória, só a troca de senha é permitida até a pessoa definir a dela.
 */
@Component
public class AutenticacaoInterceptor implements HandlerInterceptor {

    /** Atributo da requisição com a sessão de quem está chamando. */
    public static final String SESSAO = "portaria.sessao";

    /** Cabeçalho que a tela manda nas atualizações automáticas (não contam como uso da sessão). */
    public static final String ATUALIZACAO_AUTOMATICA = "X-Atualizacao-Automatica";

    private static final Logger seguranca = LoggerFactory.getLogger("SEGURANCA");

    @Autowired
    private SessaoService sessaoService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // A consulta prévia do navegador (CORS) não leva o token
        if (HttpMethod.OPTIONS.matches(request.getMethod())) return true;

        boolean contaComoUso = request.getHeader(ATUALIZACAO_AUTOMATICA) == null;
        Conferencia conferencia = sessaoService.conferir(token(request), contaComoUso);
        if (!conferencia.valida()) {
            throw new UnauthorizedException(conferencia.motivo() == Motivo.INATIVIDADE
                    ? "Sua sessão foi encerrada por inatividade. Entre novamente."
                    : "Sua sessão expirou. Entre novamente.");
        }
        Sessao sessao = conferencia.sessao();

        if (sessao.trocarSenha() && !request.getRequestURI().equals("/api/senha")) {
            throw new ForbiddenException("Troque a senha provisória antes de usar o sistema.");
        }
        if (request.getRequestURI().startsWith("/api/funcionarios") && sessao.perfil() != Perfil.ADMINISTRADOR) {
            seguranca.warn("Acesso negado: '{}' (perfil {}) tentou {} {}", sessao.nome(), sessao.perfil(),
                    request.getMethod(), request.getRequestURI());
            throw new ForbiddenException("Apenas o administrador pode gerenciar funcionários.");
        }
        request.setAttribute(SESSAO, sessao);
        return true;
    }

    /** "Authorization: Bearer abc123" -> "abc123" */
    public static String token(HttpServletRequest request) {
        String cabecalho = request.getHeader("Authorization");
        if (cabecalho == null || !cabecalho.regionMatches(true, 0, "Bearer ", 0, 7)) return null;
        return cabecalho.substring(7).trim();
    }
}
