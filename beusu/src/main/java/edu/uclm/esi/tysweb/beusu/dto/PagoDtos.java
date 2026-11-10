package edu.uclm.esi.tysweb.beusu.dto;

/** DTOs del flujo de pago (anexo 11.3 del enunciado). */
public final class PagoDtos {
    private PagoDtos() { }

    /** concepto: COMPRA_BICIS (empleado, con compraId de bealquileres) o CUOTA (ciudadano, 100 euros). */
    public record PrepayRequest(String concepto, String compraId) { }

    public record PrepayResponse(String pagoId, String clientSecret, long importeCentimos,
            String publicKey, boolean simulado) { }

    public record ConfirmRequest(String pagoId) { }

    public record ConfirmResponse(String pagoId, String estado, String mensaje) { }

    public record PaymentsConfig(String publicKey, boolean simulado, long cuotaCentimos) { }

    /** Lo que devuelve bealquileres sobre una compra preasignada. */
    public record CompraInfo(String id, String municipio, int cantidad, long importeCentimos,
            String estado, String expira) { }
}
