package com.bcsystems.siga.service;

import com.bcsystems.siga.dto.PersonaDocumentoResponse;
import com.bcsystems.siga.dto.TipoDocumentoPersonaResponse;
import org.springframework.core.io.Resource;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface PersonaDocumentoService {
    List<TipoDocumentoPersonaResponse> tipos();
    List<PersonaDocumentoResponse> listar(Integer personaId);
    PersonaDocumentoResponse subir(Integer personaId, String tipo, MultipartFile archivo);
    PersonaDocumentoResponse firmar(Integer personaId, String tipo, MultipartFile firmaImagen, String ip, String userAgent);
    DocumentoArchivo descargar(Integer personaId, String tipo);
    void eliminar(Integer personaId, String tipo);

    record DocumentoArchivo(Resource recurso, String nombre, String tipoContenido) {}
}
