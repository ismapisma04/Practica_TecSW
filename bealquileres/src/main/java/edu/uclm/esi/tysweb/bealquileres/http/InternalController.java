package edu.uclm.esi.tysweb.bealquileres.http;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.AlquilerDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.CompraDto;
import edu.uclm.esi.tysweb.bealquileres.dto.Dtos.DejarRequest;
import edu.uclm.esi.tysweb.bealquileres.services.AlquilerService;
import edu.uclm.esi.tysweb.bealquileres.services.CompraService;
import io.swagger.v3.oas.annotations.Hidden;

/**
 * Operaciones entre backends, protegidas con la clave interna (InternalKeyInterceptor):
 * - beusu consulta y confirma compras tras verificar el pago (anexo 11.3, 4.3.1.2).
 * - el simulador notifica la llegada de una bici a su destino (caso de uso Dejar).
 */
@Hidden
@RestController
@RequestMapping("/api/internal")
public class InternalController {

    private final CompraService compraService;
    private final AlquilerService alquilerService;

    public InternalController(CompraService compraService, AlquilerService alquilerService) {
        this.compraService = compraService;
        this.alquilerService = alquilerService;
    }

    @GetMapping("/compras/{id}")
    public CompraDto compra(@PathVariable String id) {
        return compraService.get(id);
    }

    /** beusu, al empezar el pago: comprueba que la preasignación sigue vigente y la renueva. */
    @PostMapping("/compras/{id}/renovar")
    public CompraDto renovar(@PathVariable String id) {
        return compraService.renovar(id);
    }

    @PostMapping("/compras/{id}/confirmar")
    public CompraDto confirmar(@PathVariable String id) {
        return compraService.confirmar(id);
    }

    @PostMapping("/alquileres/{id}/dejar")
    public AlquilerDto dejar(@PathVariable Long id, @RequestBody DejarRequest req) {
        return alquilerService.dejar(id, req.distanciaMetros(), req.bateria());
    }
}
