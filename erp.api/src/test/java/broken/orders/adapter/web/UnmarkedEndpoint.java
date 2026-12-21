package broken.orders.adapter.web;

class UnmarkedEndpoint {

    record ChangeRequest() {}

    @org.springframework.web.bind.annotation.GetMapping("/orders")
    void open() {}
}
