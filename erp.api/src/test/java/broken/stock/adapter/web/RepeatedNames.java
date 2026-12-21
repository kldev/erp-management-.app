package broken.stock.adapter.web;

class RepeatedNames {

    record ChangeRequest() {}

    @org.springframework.web.bind.annotation.GetMapping("/stock")
    void open() {}
}
