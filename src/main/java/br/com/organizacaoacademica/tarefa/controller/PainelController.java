package br.com.organizacaoacademica.tarefa.controller;

import br.com.organizacaoacademica.tarefa.dto.PainelResponse;
import br.com.organizacaoacademica.tarefa.service.PainelService;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/painel")
public class PainelController {

	private final PainelService painelService;

	public PainelController(PainelService painelService) {
		this.painelService = painelService;
	}

	@GetMapping
	public PainelResponse buscar(Authentication authentication) {
		return painelService.buscar(authentication.getName());
	}
}
