package apap.tk.c01.kd1.service;

import apap.tk.c01.kd1.dto.response.StatistikResponse;

public interface StatistikService {

    StatistikResponse getStatistik(Integer tahun, String periodeType, String filterValue);
}

