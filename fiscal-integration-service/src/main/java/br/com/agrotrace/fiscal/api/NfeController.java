package br.com.agrotrace.fiscal.api;

import br.com.agrotrace.fiscal.nfe.NfeAccessKey;
import br.com.agrotrace.fiscal.nfe.NfeRecord;
import br.com.agrotrace.fiscal.nfe.NfeValidationService;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/fiscal/nfe")
@Tag(name = "NF-e", description = "Validação de notas fiscais eletrônicas")
public class NfeController {

    private final NfeValidationService service;

    public NfeController(NfeValidationService service) {
        this.service = service;
    }

    @PostMapping("/validate")
    public NfeRecord validate(@Valid @RequestBody ValidateNfeRequest request) {
        return service.validate(new NfeAccessKey(request.accessKey()));
    }

    @GetMapping("/{accessKey}")
    public NfeRecord find(@PathVariable String accessKey) {
        return service.find(new NfeAccessKey(accessKey));
    }

    public record ValidateNfeRequest(
            @NotBlank @Schema(example = "51260211222333000181550010000012311123456783") String accessKey) {
    }
}
