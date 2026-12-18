package com.hayaath.pos.billing;

import com.hayaath.pos.auth.Auth;
import com.hayaath.pos.auth.Role;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class BillController {
    private final BillService service;
    private final BillRepository bills;

    public BillController(BillService service, BillRepository bills) {
        this.service = service;
        this.bills = bills;
    }

    @GetMapping("/orders/{orderId}/bill-preview")
    public Bill preview(@PathVariable Long orderId, @RequestParam(required = false) String discountType,
                        @RequestParam(required = false) BigDecimal discountValue) {
        return service.preview(orderId, new BillCalculator.Discount(discountType, discountValue, null));
    }

    @PostMapping("/orders/{orderId}/bill")
    public Bill generate(@PathVariable Long orderId, @RequestBody BillService.BillRequest req) {
        return service.generate(orderId, req, Auth.require(Role.ADMIN, Role.CASHIER));
    }

    @GetMapping("/bills/{id}")
    public Bill get(@PathVariable Long id) { return service.get(id); }

    @GetMapping("/bills")
    public List<Bill> list(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        Auth.require(Role.ADMIN, Role.CASHIER);
        LocalDate d = date == null ? LocalDate.now() : date;
        return bills.findByCreatedAtBetweenOrderByIdDesc(d.atStartOfDay(), d.plusDays(1).atStartOfDay());
    }

    @PostMapping("/bills/{id}/pay")
    public Bill pay(@PathVariable Long id, @RequestBody BillService.PayRequest req) {
        Auth.require(Role.ADMIN, Role.CASHIER);
        return service.pay(id, req);
    }

    @PostMapping("/bills/{id}/reopen")
    public void reopen(@PathVariable Long id, @RequestBody(required = false) BillService.CancelRequest req) {
        service.reopen(id, req, Auth.require(Role.ADMIN, Role.CASHIER));
    }
}
