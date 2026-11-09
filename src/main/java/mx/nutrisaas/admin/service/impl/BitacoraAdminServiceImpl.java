package mx.nutrisaas.admin.service.impl;

import mx.nutrisaas.admin.dto.BitacoraAdminResponse;
import mx.nutrisaas.admin.repository.BitacoraAdminRepository;
import mx.nutrisaas.admin.service.BitacoraAdminService;
import mx.nutrisaas.shared.dto.PaginaResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BitacoraAdminServiceImpl implements BitacoraAdminService {

    private final BitacoraAdminRepository repositorio;

    public BitacoraAdminServiceImpl(BitacoraAdminRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    @Transactional(readOnly = true)
    public PaginaResponse<BitacoraAdminResponse> listar(int pagina, int tamano) {
        long total = repositorio.total();
        var filas = repositorio.pagina(pagina, tamano).stream()
                .map(f -> new BitacoraAdminResponse(
                        f.ocurridoEn().toInstant(), f.accion(), f.consultorioId(), f.consultorio(), f.administrador(), f.detalle(), f.resultado()))
                .toList();
        return new PaginaResponse<>(filas, pagina, tamano, total, (int) Math.ceil(total / (double) tamano));
    }
}
