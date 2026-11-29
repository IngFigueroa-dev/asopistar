package com.config.spring.asopistar.asopistar_backend.service;

import com.config.spring.asopistar.asopistar_backend.dto.request.PedidoInsumoRequestDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.MetodoPagoResponseDTO;
import com.config.spring.asopistar.asopistar_backend.dto.response.PedidoInsumoResponseDTO;
import java.util.List;
import java.util.Map;

public interface PedidoInsumoService {
    List<PedidoInsumoResponseDTO> listar();
    PedidoInsumoResponseDTO       buscarPorId(Integer id);
    Map<String, Long>             resumen();
    List<MetodoPagoResponseDTO>   metodosPago();
    PedidoInsumoResponseDTO       comprar(PedidoInsumoRequestDTO dto);
    PedidoInsumoResponseDTO       entregar(Integer id);
}
