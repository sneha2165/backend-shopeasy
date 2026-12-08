package com.fashionapp.order.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fashionapp.auth.repository.UserRepository;
import com.fashionapp.common.AppException;
import com.fashionapp.common.BadRequestException;
import com.fashionapp.notification.service.EmailService;
import com.fashionapp.order.dto.CreateOrderRequest;
import com.fashionapp.order.dto.DeliveryAddressRequest;
import com.fashionapp.order.dto.OrderItemRequest;
import com.fashionapp.order.dto.OrderItemResponse;
import com.fashionapp.order.dto.OrderResponse;
import com.fashionapp.order.dto.PayUCheckoutResponse;
import com.fashionapp.order.dto.RazorpayOrderResponse;
import com.fashionapp.order.dto.RazorpayPaymentVerificationRequest;
import com.fashionapp.order.entity.CustomerOrder;
import com.fashionapp.order.repository.OrderRepository;
import com.fashionapp.security.UserPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final OrderRepository orderRepository;
    private final ObjectMapper objectMapper;
    private final RazorpayGateway razorpayGateway;
    private final PayUGateway payUGateway;
    private final UserRepository userRepository;
    private final EmailService emailService;

    @Transactional
    public OrderResponse createOrder(CreateOrderRequest request, UserPrincipal customer) {
        if (!"COD".equals(request.getPaymentMethod())) {
            throw new BadRequestException("Use the selected online payment checkout endpoint for online payments.");
        }

        PreparedOrder prepared = prepareOrder(request);
        CustomerOrder order = newOrder(prepared, customer, "COD", "PLACED");
        order.setDeliveryOtp(generateDeliveryOtp());
        order = orderRepository.save(order);

        OrderResponse response = toResponse(order, prepared.address(), prepared.items());
        notifyCustomerOrderStatus(order, response.getItems(), customer.getEmail(), customer.getFullName());
        return response;
    }

    @Transactional
    public RazorpayOrderResponse createRazorpayOrder(CreateOrderRequest request, UserPrincipal customer) {
        if (!"RAZORPAY_TEST".equals(request.getPaymentMethod())) {
            throw new BadRequestException("Select Razorpay Test Mode to create an online payment.");
        }

        if (!razorpayGateway.isTestModeConfigured()) {
            throw new AppException(
                    "Razorpay Test Mode is not configured. Cash on Delivery is still available.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        PreparedOrder prepared = prepareOrder(request);
        long amountPaise = prepared.total().movePointRight(2).longValueExact();
        if (amountPaise < 100) {
            throw new BadRequestException("Razorpay orders must be at least ₹1.00.");
        }
        CustomerOrder order = orderRepository.saveAndFlush(
                newOrder(prepared, customer, "RAZORPAY_TEST", "PAYMENT_PENDING")
        );
        String receipt = orderNumber(order.getId());
        var gatewayOrder = razorpayGateway.createOrder(amountPaise, receipt);
        String gatewayOrderId = gatewayOrder.path("id").asText();
        if (!StringUtils.hasText(gatewayOrderId)
                || gatewayOrder.path("amount").asLong(-1) != amountPaise
                || !"INR".equals(gatewayOrder.path("currency").asText())) {
            throw new AppException("Razorpay returned an order that does not match the ShopEasy order.", HttpStatus.BAD_GATEWAY);
        }
        order.setRazorpayOrderId(gatewayOrderId);
        orderRepository.save(order);

        return RazorpayOrderResponse.builder()
                .shopEasyOrderId(order.getId())
                .orderNumber(orderNumber(order.getId()))
                .razorpayOrderId(gatewayOrderId)
                .keyId(razorpayGateway.getTestKeyId())
                .amount(amountPaise)
                .currency("INR")
                .name("ShopEasy")
                .description("ShopEasy order " + receipt)
                .prefillName(prepared.address().getFullName())
                .prefillEmail(customer.getEmail())
                .prefillContact(prepared.address().getPhoneNumber())
                .build();
    }

    @Transactional
    public OrderResponse verifyRazorpayPayment(
            Long orderId,
            RazorpayPaymentVerificationRequest request,
            UserPrincipal customer) {
        CustomerOrder order = orderRepository.findByIdAndUserId(orderId, customer.getId())
                .orElseThrow(() -> new AppException("Order was not found.", HttpStatus.NOT_FOUND));

        if (!"RAZORPAY_TEST".equals(order.getPaymentMethod())
                || !StringUtils.hasText(order.getRazorpayOrderId())
                || !order.getRazorpayOrderId().equals(request.getRazorpayOrderId())) {
            throw new BadRequestException("The Razorpay order does not match this ShopEasy order.");
        }
        if (!razorpayGateway.isValidPaymentSignature(
                order.getRazorpayOrderId(),
                request.getRazorpayPaymentId(),
                request.getRazorpaySignature())) {
            throw new BadRequestException("Razorpay payment signature verification failed.");
        }

        if ("PAID".equals(order.getPaymentStatus())) {
            if (!request.getRazorpayPaymentId().equals(order.getRazorpayPaymentId())) {
                throw new BadRequestException("This ShopEasy order is already paid by a different payment.");
            }
            return toResponse(order);
        }

        var payment = razorpayGateway.fetchPayment(request.getRazorpayPaymentId());
        long expectedAmountPaise = order.getTotalAmount().movePointRight(2).longValueExact();
        if (!order.getRazorpayOrderId().equals(payment.path("order_id").asText())
                || payment.path("amount").asLong(-1) != expectedAmountPaise
                || !"INR".equals(payment.path("currency").asText())
                || !"captured".equals(payment.path("status").asText())) {
            throw new BadRequestException(
                    "Razorpay has not confirmed a captured payment for this order. Your ShopEasy order remains unpaid."
            );
        }

        order.setRazorpayPaymentId(request.getRazorpayPaymentId());
        order.setPaymentStatus("PAID");
        order.setOrderStatus("PLACED");
        if (!StringUtils.hasText(order.getDeliveryOtp())) {
            order.setDeliveryOtp(generateDeliveryOtp());
        }
        order = orderRepository.save(order);

        OrderResponse response = toResponse(order);
        notifyCustomerOrderStatus(order, response.getItems(), customer.getEmail(), customer.getFullName());
        return response;
    }

    @Transactional
    public PayUCheckoutResponse createPayUOrder(
            CreateOrderRequest request,
            UserPrincipal customer,
            String callbackUrl) {
        if (!"PAYU_TEST".equals(request.getPaymentMethod())) {
            throw new BadRequestException("Select PayU Test Mode to create a PayU payment.");
        }
        if (!payUGateway.isConfigured()) {
            throw new AppException(
                    "PayU Test Mode is not configured in .env. Cash on Delivery is still available.",
                    HttpStatus.SERVICE_UNAVAILABLE
            );
        }

        PreparedOrder prepared = prepareOrder(request);
        if (prepared.total().compareTo(new BigDecimal("1.00")) < 0) {
            throw new BadRequestException("PayU orders must be at least ₹1.00.");
        }

        CustomerOrder order = orderRepository.saveAndFlush(
                newOrder(prepared, customer, "PAYU_TEST", "PAYMENT_PENDING")
        );

        String receipt = orderNumber(order.getId());
        String txnid = "SE" + order.getId() + "T" + System.currentTimeMillis();
        order.setPayuTxnId(txnid);
        orderRepository.save(order);

        String amount = prepared.total().setScale(2, RoundingMode.HALF_UP).toPlainString();
        String productinfo = "ShopEasy Order " + receipt;
        String firstname = prepared.address().getFullName();
        String email = StringUtils.hasText(customer.getEmail()) ? customer.getEmail().trim() : "customer@shopeasy.local";
        String phone = prepared.address().getPhoneNumber();
        String hash = payUGateway.computeRequestHash(txnid, amount, productinfo, firstname, email);

        return PayUCheckoutResponse.builder()
                .shopEasyOrderId(order.getId())
                .orderNumber(receipt)
                .actionUrl(payUGateway.getPaymentActionUrl())
                .key(payUGateway.getMerchantKey())
                .txnid(txnid)
                .amount(amount)
                .productinfo(productinfo)
                .firstname(firstname)
                .email(email)
                .phone(phone)
                .surl(callbackUrl)
                .furl(callbackUrl)
                .hash(hash)
                .build();
    }

    @Transactional
    public PayUCallbackResult handlePayUCallback(Map<String, String> params) {
        String txnid = params.get("txnid");
        String status = params.get("status");
        String amount = params.get("amount");
        String productinfo = params.get("productinfo");
        String firstname = params.get("firstname");
        String email = params.get("email");
        String mihpayid = params.get("mihpayid");
        String additionalCharges = params.get("additionalCharges");
        String suppliedHash = params.get("hash");

        if (!StringUtils.hasText(txnid)) {
            return new PayUCallbackResult(null, false);
        }

        CustomerOrder order = orderRepository.findByPayuTxnId(txnid).orElse(null);
        if (order == null) {
            return new PayUCallbackResult(null, false);
        }

        if ("PAID".equals(order.getPaymentStatus())) {
            return new PayUCallbackResult(order.getId(), true);
        }

        boolean validHash = payUGateway.isValidResponseHash(
                status, txnid, amount, productinfo, firstname, email, additionalCharges, suppliedHash
        );

        if (!validHash || !"success".equalsIgnoreCase(status)) {
            order.setPaymentStatus("FAILED");
            orderRepository.save(order);
            return new PayUCallbackResult(order.getId(), false);
        }

        boolean verifiedWithApi = payUGateway.verifyTransactionWithPayU(txnid, order.getTotalAmount());
        if (!verifiedWithApi) {
            order.setPaymentStatus("FAILED");
            orderRepository.save(order);
            return new PayUCallbackResult(order.getId(), false);
        }

        order.setPayuMihpayId(mihpayid);
        order.setPaymentStatus("PAID");
        order.setOrderStatus("PLACED");
        if (!StringUtils.hasText(order.getDeliveryOtp())) {
            order.setDeliveryOtp(generateDeliveryOtp());
        }
        order = orderRepository.save(order);

        OrderResponse response = toResponse(order);
        notifyCustomerOrderByUserId(order, response.getItems());
        return new PayUCallbackResult(order.getId(), true);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrderForCustomer(Long orderId, UserPrincipal customer) {
        CustomerOrder order = orderRepository.findByIdAndUserId(orderId, customer.getId())
                .orElseThrow(() -> new AppException("Order was not found.", HttpStatus.NOT_FOUND));
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getOrdersForCustomer(UserPrincipal customer) {
        return orderRepository.findAllByUserIdOrderByOrderDateDesc(customer.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public OrderResponse cancelOrderForCustomer(Long orderId, UserPrincipal customer) {
        CustomerOrder order = orderRepository.findByIdAndUserId(orderId, customer.getId())
                .orElseThrow(() -> new AppException("Order was not found.", HttpStatus.NOT_FOUND));
        if (!"PLACED".equals(order.getOrderStatus())) {
            throw new BadRequestException("Only orders in PLACED status can be cancelled.");
        }
        boolean isPaidOnline = ("RAZORPAY_TEST".equals(order.getPaymentMethod()) || "PAYU_TEST".equals(order.getPaymentMethod()))
                && "PAID".equals(order.getPaymentStatus());
        if (isPaidOnline) {
            throw new BadRequestException("Paid online orders cannot be self-cancelled here. Please contact support.");
        }
        order.setOrderStatus("CANCELLED");
        order = orderRepository.save(order);
        OrderResponse response = toResponse(order);
        notifyCustomerOrderStatus(order, response.getItems(), customer.getEmail(), customer.getFullName());
        return response;
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrdersForAdmin() {
        return orderRepository.findAllByOrderByOrderDateDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public OrderResponse updateOrderStatusForAdmin(Long orderId, String requestedStatus) {
        CustomerOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new AppException("Order was not found.", HttpStatus.NOT_FOUND));
        String currentStatus = order.getOrderStatus();
        boolean isOnlineGateway = "RAZORPAY_TEST".equals(order.getPaymentMethod())
                || "PAYU_TEST".equals(order.getPaymentMethod());

        boolean allowed = switch (currentStatus) {
            case "PAYMENT_PENDING" -> false;
            case "PLACED" -> "SHIPPED".equals(requestedStatus)
                    || ("CANCELLED".equals(requestedStatus)
                    && !(isOnlineGateway && "PAID".equals(order.getPaymentStatus())));
            case "SHIPPED" -> "DELIVERED".equals(requestedStatus);
            default -> false;
        };
        if (!allowed) {
            throw new BadRequestException("Order status cannot change from " + currentStatus + " to " + requestedStatus + ".");
        }
        if ("SHIPPED".equals(requestedStatus)
                && isOnlineGateway
                && !"PAID".equals(order.getPaymentStatus())) {
            throw new BadRequestException("An online payment order must be paid before it can be shipped.");
        }

        order.setOrderStatus(requestedStatus);
        if ("SHIPPED".equals(requestedStatus) && !StringUtils.hasText(order.getDeliveryOtp())) {
            order.setDeliveryOtp(generateDeliveryOtp());
        }
        order = orderRepository.save(order);

        OrderResponse response = toResponse(order);
        if ("SHIPPED".equals(requestedStatus) || "DELIVERED".equals(requestedStatus)) {
            notifyCustomerOrderByUserId(order, response.getItems());
        }
        return response;
    }

    private void notifyCustomerOrderByUserId(CustomerOrder order, List<OrderItemResponse> items) {
        userRepository.findById(order.getUserId()).ifPresent(user ->
                emailService.sendOrderStatusEmail(user.getEmail(), user.getFullName(), order, items)
        );
    }

    private void notifyCustomerOrderStatus(
            CustomerOrder order,
            List<OrderItemResponse> items,
            String email,
            String fullName) {
        if (StringUtils.hasText(email)) {
            emailService.sendOrderStatusEmail(email, fullName, order, items);
        } else {
            notifyCustomerOrderByUserId(order, items);
        }
    }

    private String generateDeliveryOtp() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    private PreparedOrder prepareOrder(CreateOrderRequest request) {
        List<OrderItemRequest> items = request.getItems().stream()
                .map(this::normalizeItem)
                .toList();
        BigDecimal itemsTotal = items.stream()
                .map(item -> item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal deliveryCharge = request.getDeliveryCharge() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : request.getDeliveryCharge().setScale(2, RoundingMode.HALF_UP);
        BigDecimal calculatedTotal = itemsTotal.add(deliveryCharge).setScale(2, RoundingMode.HALF_UP);
        BigDecimal submittedTotal = request.getTotal().setScale(2, RoundingMode.HALF_UP);

        if (calculatedTotal.compareTo(submittedTotal) != 0) {
            throw new BadRequestException("Order total does not match the submitted item prices, quantities, and delivery fee.");
        }

        return new PreparedOrder(calculatedTotal, normalizeAddress(request.getDeliveryAddress()), items);
    }

    private CustomerOrder newOrder(PreparedOrder prepared, UserPrincipal customer, String paymentMethod, String status) {
        try {
            return CustomerOrder.builder()
                    .userId(customer.getId())
                    .totalAmount(prepared.total())
                    .orderStatus(status)
                    .shippingAddress(objectMapper.writeValueAsString(prepared.address()))
                    .itemsJson(objectMapper.writeValueAsString(prepared.items()))
                    .paymentMethod(paymentMethod)
                    .paymentStatus("PENDING")
                    .build();
        } catch (JsonProcessingException exception) {
            log.error("Could not serialize order details for customer {}.", customer.getId(), exception);
            throw new AppException("Order details could not be saved.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private OrderResponse toResponse(CustomerOrder order) {
        try {
            DeliveryAddressRequest address = objectMapper.readValue(order.getShippingAddress(), DeliveryAddressRequest.class);
            List<OrderItemRequest> items = objectMapper.readerForListOf(OrderItemRequest.class)
                    .readValue(order.getItemsJson());
            return toResponse(order, address, items);
        } catch (JsonProcessingException exception) {
            log.error("Could not read saved order details for order {}.", order.getId(), exception);
            throw new AppException("Saved order details could not be read.", HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }

    private OrderResponse toResponse(CustomerOrder order, DeliveryAddressRequest address, List<OrderItemRequest> items) {
        List<OrderItemResponse> responseItems = items.stream()
                .map(item -> OrderItemResponse.builder()
                        .productId(item.getProductId())
                        .title(item.getTitle())
                        .quantity(item.getQuantity())
                        .unitPrice(item.getUnitPrice())
                        .lineTotal(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                        .build())
                .toList();

        BigDecimal itemsSubtotal = responseItems.stream()
                .map(OrderItemResponse::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal deliveryCharge = order.getTotalAmount().subtract(itemsSubtotal).max(BigDecimal.ZERO);

        return OrderResponse.builder()
                .id(order.getId())
                .orderNumber(orderNumber(order.getId()))
                .orderStatus(order.getOrderStatus())
                .paymentMethod(order.getPaymentMethod())
                .paymentStatus(order.getPaymentStatus())
                .deliveryOtp(order.getDeliveryOtp())
                .deliveryCharge(deliveryCharge)
                .total(order.getTotalAmount())
                .deliveryAddress(address)
                .items(responseItems)
                .orderDate(order.getOrderDate())
                .build();
    }

    private String orderNumber(Long id) {
        return String.format(Locale.ROOT, "SE-%08d", id);
    }

    private DeliveryAddressRequest normalizeAddress(DeliveryAddressRequest address) {
        return new DeliveryAddressRequest(
                address.getFullName().trim(),
                address.getPhoneNumber().trim(),
                address.getHouseAddress().trim(),
                address.getArea().trim(),
                address.getCity().trim(),
                address.getState().trim(),
                address.getPinCode().trim(),
                address.getDeliveryInstructions() == null ? "" : address.getDeliveryInstructions().trim(),
                address.getLandmark() == null ? null : address.getLandmark().trim(),
                address.getDistrict() == null ? null : address.getDistrict().trim(),
                address.getAddressType() == null ? null : address.getAddressType().trim(),
                address.getLatitude(),
                address.getLongitude()
        );
    }

    private OrderItemRequest normalizeItem(OrderItemRequest item) {
        OrderItemRequest normalized = new OrderItemRequest();
        normalized.setProductId(item.getProductId());
        normalized.setTitle(item.getTitle().trim());
        normalized.setUnitPrice(item.getUnitPrice().setScale(2, RoundingMode.HALF_UP));
        normalized.setQuantity(item.getQuantity());
        return normalized;
    }

    public record PayUCallbackResult(Long orderId, boolean success) {
    }

    private record PreparedOrder(
            BigDecimal total,
            DeliveryAddressRequest address,
            List<OrderItemRequest> items) {
    }
}
