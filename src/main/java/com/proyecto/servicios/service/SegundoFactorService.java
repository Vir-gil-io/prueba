package com.proyecto.servicios.service;

import com.proyecto.servicios.model.seguridad.CodigoTotpRequest;
import com.proyecto.servicios.model.seguridad.CodigosRecuperacionResponse;
import com.proyecto.servicios.model.seguridad.EnrolamientoTotpResponse;
import com.proyecto.servicios.model.seguridad.ReinicioSegundoFactorRequest;
import com.proyecto.servicios.security.UsuarioAutenticado;

/** App autenticadora (TOTP) y códigos de recuperación del usuario. */
public interface SegundoFactorService {

    /** Genera un secreto nuevo sin activarlo; reemplaza un enrolamiento que no se confirmó. */
    EnrolamientoTotpResponse enrolar(UsuarioAutenticado usuario);

    /** Confirma el enrolamiento con un primer código y entrega los códigos de recuperación. */
    CodigosRecuperacionResponse activar(UsuarioAutenticado usuario, CodigoTotpRequest request);

    /** Quita la app autenticadora y los códigos de recuperación; pide un código vigente. */
    void desactivar(UsuarioAutenticado usuario, CodigoTotpRequest request);

    /** Invalida los códigos de recuperación y entrega otros; pide un código vigente. */
    CodigosRecuperacionResponse regenerarCodigos(UsuarioAutenticado usuario, CodigoTotpRequest request);

    /**
     * El ejecutivo quita el segundo factor de un cliente y cierra su sesión; el cliente vuelve a entrar
     * con el código por correo.
     */
    void reiniciar(ReinicioSegundoFactorRequest request, UsuarioAutenticado ejecutivo);

    boolean totpActivo(Integer usuarioId);

    boolean tieneCodigosRecuperacion(Integer usuarioId);

    /** Verifica un código de la app; un código aceptado no vuelve a servir. */
    boolean verificarTotp(Integer usuarioId, String codigo);

    /** Gasta un código de recuperación; acepta minúsculas, espacios y sin guion. */
    boolean usarCodigoRecuperacion(Integer usuarioId, String codigo);
}
