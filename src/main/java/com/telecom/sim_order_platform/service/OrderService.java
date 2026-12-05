package com.telecom.sim_order_platform.service;

import com.telecom.sim_order_platform.dto.CreateOrderRequest;
import com.telecom.sim_order_platform.dto.CreateOrderResponse;
import com.telecom.sim_order_platform.dto.OrderResponse;
import com.telecom.sim_order_platform.model.OrderStatus;
import com.telecom.sim_order_platform.model.SimOrder;
import com.telecom.sim_order_platform.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    //final - Cannot be reassigned after initialization
    /*
    Keyword	 -----  Field	---------------------------- Method
    static	        Shared class-level state    	    No implicit object context
    final	        Prevents reassignment	            Prevents overriding or hiding
    static final	Shared, non-reassignable field  	Class-level method that cannot be hidden
     */
    private final InventoryService inventoryService;

    public OrderService(OrderRepository orderRepository, InventoryService inventoryService){
        this.orderRepository = orderRepository;
        this.inventoryService = inventoryService;
    }

    public CreateOrderResponse createOrder(CreateOrderRequest request){

        SimOrder order = new SimOrder(
                UUID.randomUUID().toString(),
                request.customerId(),
                request.simType(),
                request.planCode(),
                OrderStatus.CREATED
        );

        orderRepository.save(order);

        return new CreateOrderResponse(
                order.orderId(),
                order.customerId(),
                order.status()
        );
    }

    public Optional<OrderResponse> getOrderById(String orderId){

        return orderRepository.findById(orderId)
                .map(order -> new OrderResponse(
                        order.orderId(),
                        order.customerId(),
                        order.simType(),
                        order.planCode(),
                        order.status()
                ));
    }


    @Transactional
    public Optional<OrderResponse> reserveInventory(String orderId) {

        return orderRepository.findByIdForUpdate(orderId).map(
                order -> {
                    SimOrder updatedOrder = order.markInventoryReserved();

                    inventoryService.reserveInventory( //Joins the existing transaction
                            order.orderId(),
                            order.simType()
                    );

                    orderRepository.save(updatedOrder);

                    return new OrderResponse(
                            updatedOrder.orderId(),
                            updatedOrder.customerId(),
                            updatedOrder.simType(),
                            updatedOrder.planCode(),
                            updatedOrder.status()
                    );
                });

        // OLD CODE:
        // return transitionOrder(orderId, SimOrder::markInventoryReserved);
        //SimOrder::markInventoryReserved =means: order -> order.markInventoryReserved()
    }
    @Transactional
    public Optional<OrderResponse> confirmOrder(String orderId) {
        return transitionOrder(orderId, SimOrder::markConfirmed); //method reference operator ::
    }

    @Transactional
    public Optional<OrderResponse> dispatchOrder(String orderId) {
        return transitionOrder(orderId, SimOrder::markDispatched);
    }

    @Transactional
    public Optional<OrderResponse> activateOrder(String orderId) {
        return transitionOrder(orderId, SimOrder::markActivated);
    }

    @Transactional
    public Optional<OrderResponse> rejectOrder(String orderId) {
        return transitionOrder(orderId, SimOrder::markRejected);
    }


    //---------------------------------------------------------------//

    private Optional<OrderResponse> transitionOrder(String orderId, Function<SimOrder,SimOrder> transition){
        return orderRepository.findByIdForUpdate(orderId)
                .map(order -> {
                    SimOrder updatedOrder =  transition.apply(order);
                    orderRepository.save(updatedOrder);

                    return new OrderResponse(
                            updatedOrder.orderId(),
                            updatedOrder.customerId(),
                            updatedOrder.simType(),
                            updatedOrder.planCode(),
                            updatedOrder.status()
                    );
                });
    }


}
