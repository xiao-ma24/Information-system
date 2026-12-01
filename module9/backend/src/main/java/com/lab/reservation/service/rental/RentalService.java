package com.lab.reservation.service.rental;

import com.lab.reservation.common.PageResult;
import com.lab.reservation.dto.RescheduleDTO;
import com.lab.reservation.dto.rental.RentalDTO;
import com.lab.reservation.vo.rental.RentalVO;

public interface RentalService {

    RentalVO create(RentalDTO.Create request);

    PageResult<RentalVO> list(RentalDTO.Query query);

    RentalVO detail(Long id);

    RentalVO updatePayment(Long id, RentalDTO.Payment request);

    RentalVO handover(Long id, RentalDTO.Handover request);

    RentalVO returnRental(Long id, RentalDTO.Return request);

    void reschedule(Long id, RescheduleDTO.Create request);

    void cancel(Long id);
}
