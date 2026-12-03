package com.proyecto.servicios.mapper;

import com.proyecto.servicios.entity.onboarding.Usuario;
import com.proyecto.servicios.model.onboarding.UsuarioResponse;
import org.springframework.stereotype.Component;

@Component
public class UsuarioMapper {

    /** Nunca se expone el hash de la contraseña. */
    public UsuarioResponse toResponse(Usuario usuario) {
        return new UsuarioResponse(
                usuario.getId(),
                usuario.getClienteId(),
                usuario.getRol(),
                usuario.getCorreo(),
                usuario.isActivo(),
                usuario.getFechaCreacion(),
                usuario.getFechaActualizacion(),
                usuario.getUltimoAcceso());
    }
}
