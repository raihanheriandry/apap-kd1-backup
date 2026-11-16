package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.request.CreateSimpananPokokRequest;
import apap.tk.c01.kd1.dto.request.CreateSimpananRequest;
import apap.tk.c01.kd1.model.Simpanan;

import java.util.List;

public interface SimpananService {

    List<Simpanan> getAllSimpanan(String search, String jenis, String periode, Long nominalMin, Long nominalMax);

    Simpanan getSimpananById(String id);

    Simpanan createSimpananPokok(CreateSimpananPokokRequest request);

    Simpanan createSimpanan(CreateSimpananRequest request);
}

