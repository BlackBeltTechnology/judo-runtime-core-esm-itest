package hu.blackbelt.judo.runtime.core.dao.rdbms;

/*-
 * #%L
 * JUDO Runtime Core :: ESM :: ITest
 * %%
 * Copyright (C) 2018 - 2023 BlackBelt Technology
 * %%
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License 2.0 which is available at
 * http://www.eclipse.org/legal/epl-2.0.
 *
 * This Source Code may also be made available under the following Secondary
 * Licenses when the conditions for such availability set forth in the Eclipse
 * Public License, v. 2.0 are satisfied: GNU General Public License, version 2
 * with the GNU Classpath Exception which is
 * available at https://www.gnu.org/software/classpath/license.html.
 *
 * SPDX-License-Identifier: EPL-2.0 OR GPL-2.0 WITH Classpath-exception-2.0
 * #L%
 */

import com.google.common.collect.ImmutableList;
import hu.blackbelt.judo.dao.api.Payload;
import hu.blackbelt.judo.meta.psm.namespace.Model;
import hu.blackbelt.judo.meta.psm.runtime.PsmModel;
import hu.blackbelt.judo.meta.psm.support.PsmModelResourceSupport;
import hu.blackbelt.judo.runtime.api.demo.services.categoryinfo.CategoryInfo;
import hu.blackbelt.judo.runtime.api.demo.services.categoryinfo.CategoryInfoAttribute;
import hu.blackbelt.judo.runtime.api.demo.services.categoryinfo.CategoryInfoIdentifier;
import hu.blackbelt.judo.runtime.api.demo.services.categoryinfo.CategoryInfoMask;
import hu.blackbelt.judo.runtime.api.demo.services.internationalorderinfo.InternationalOrderInfo;
import hu.blackbelt.judo.runtime.api.demo.services.orderinfo.OrderInfo;
import hu.blackbelt.judo.runtime.api.demo.services.orderinfo.OrderInfoAttribute;
import hu.blackbelt.judo.runtime.api.demo.services.orderitem.OrderItem;
import hu.blackbelt.judo.runtime.api.demo.services.productinfo.ProductInfo;
import hu.blackbelt.judo.runtime.api.demo.services.productinfo.ProductInfoIdentifier;
import hu.blackbelt.judo.runtime.api.demo.services.shipperinfo.ShipperInfo;
import hu.blackbelt.judo.runtime.core.dao.rdbms.custom.Gps;
import hu.blackbelt.judo.runtime.core.dao.rdbms.custom.StringToGpsConverter;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeExtension;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoRuntimeFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceFixture;
import hu.blackbelt.judo.runtime.core.dao.rdbms.fixture.JudoDatasourceSingletonExtension;
import hu.blackbelt.judo.runtime.impl.demo.services.orderinfo.OrderInfoDaoImpl;
import hu.blackbelt.model.northwind.Demo;
import hu.blackbelt.structured.map.proxy.MapHolder;
import hu.blackbelt.structured.map.proxy.MapProxy;
import lombok.extern.slf4j.Slf4j;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EDataType;
import org.eclipse.emf.ecore.EReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import hu.blackbelt.judo.runtime.api.demo.types.priority.Priority;

import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static hu.blackbelt.judo.dao.api.Payload.asPayload;
import static hu.blackbelt.judo.sdk.query.Filter.THIS_NAME;
import static hu.blackbelt.judo.sdk.query.StringFilter.matches;
import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(JudoDatasourceSingletonExtension.class)
@ExtendWith(JudoRuntimeExtension.class)
@Slf4j
public class StatementExecutorTest {

    public static final String DEMO_GPS_TYPE = "demo.types.GPS";

    public static final String DEMO_SERVICE_CATEGORY_INFO = "demo.services.CategoryInfo";
    public static final String DEMO_SERVICE_PRODUCT_INFO = "demo.services.ProductInfo";
    public static final String DEMO_SERVICE_INTERNATIONAL_ORDER_INFO = "demo.services.InternationalOrderInfo";
    public static final String DEMO_INTERNAL_AP = "demo.InternalUser";
    public static final String DEMO_SERVICE_SHIPPER_INFO = "demo.services.ShipperInfo";

    public static final String DEMO_SERVICE_ORDER_INFO = "demo.services.OrderInfo";
    public static final String DEMO_SERVICE_ORDER_ITEM = "demo.services.OrderItem";

    protected String getModelName() {
        return "northwind";
    }

    protected Model getPsmModel() {
        PsmModel psmModel = new Demo().fullDemo();
        return PsmModelResourceSupport.psmModelResourceSupportBuilder().resourceSet(psmModel.getResourceSet()).uri(psmModel.getUri()).build().getStreamOf(Model.class).findFirst().orElseThrow();
    }

    @BeforeEach
    public void setup(JudoRuntimeFixture runtimeFixture, JudoDatasourceFixture datasourceFixture) {
        runtimeFixture.init(getPsmModel(), datasourceFixture);
        assertTrue(runtimeFixture.isInitialized(), "DAO initialized");
        final EDataType gpsType = runtimeFixture.getAsmUtils().resolve(DEMO_GPS_TYPE).map(dataType -> (EDataType) dataType).orElseThrow();
        runtimeFixture.getDataTypeManager().registerCustomType(gpsType, Gps.class.getName(), Collections.singleton(new StringToGpsConverter()));
    }

    @AfterEach
    public void teardown(JudoRuntimeFixture runtimeFixture) {
        runtimeFixture.dropDatabase();
    }

    private UUID init(JudoRuntimeFixture runtimeFixture) {
        final EClass categoryInfoClass = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_CATEGORY_INFO).orElseThrow();

        final Payload category1 = runtimeFixture.getDao().create(categoryInfoClass, asPayload(buildCategory1().adaptTo(Map.class)), null);
        @SuppressWarnings("unused")
        final Payload category2 = runtimeFixture.getDao().create(categoryInfoClass, asPayload(buildCategory2().adaptTo(Map.class)), null);
        final Payload category3 = runtimeFixture.getDao().create(categoryInfoClass, asPayload(buildCategory3().adaptTo(Map.class)), null);

        final EClass shipperInfoClass = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_SHIPPER_INFO).orElseThrow();
        final Payload shipper = runtimeFixture.getDao().create(shipperInfoClass, asPayload(buildShipper().adaptTo(Map.class)), null);

        final EClass productInfoClass = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_PRODUCT_INFO).orElseThrow();
        final Payload product1 = runtimeFixture.getDao().create(
                productInfoClass, asPayload(
                        buildProduct1(getIdentifierInstance(category1, CategoryInfo.class, CategoryInfoIdentifier.class)).adaptTo(Map.class)), null);
        final Payload product2 = runtimeFixture.getDao().create(
                productInfoClass, asPayload(
                        buildProduct2(getIdentifierInstance(category3, CategoryInfo.class, CategoryInfoIdentifier.class)).adaptTo(Map.class)), null);
        final Payload product3 = runtimeFixture.getDao().create(
                productInfoClass, asPayload(
                        buildProduct3(getIdentifierInstance(category1, CategoryInfo.class, CategoryInfoIdentifier.class)).adaptTo(Map.class)), null);

        final EClass orderInfoClass = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_INTERNATIONAL_ORDER_INFO).orElseThrow();

        final Payload order = runtimeFixture.getDao().create(orderInfoClass, asPayload(buildInternationalOrder(
                getIdentifierInstance(product1, ProductInfo.class, ProductInfoIdentifier.class),
                getIdentifierInstance(product2, ProductInfo.class, ProductInfoIdentifier.class),
                getIdentifierInstance(product3, ProductInfo.class, ProductInfoIdentifier.class)).adaptTo(Map.class)), null);

        runtimeFixture.getDao().setReference(
                runtimeFixture.getAsmReferenceOf(runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_INTERNATIONAL_ORDER_INFO).orElseThrow(), "shipper").orElseThrow(),
                order.getAs(UUID.class, runtimeFixture.getIdProvider().getName()),
                ImmutableList.of(shipper.getAs(UUID.class, runtimeFixture.getIdProvider().getName())));

        return order.getAs(UUID.class, runtimeFixture.getIdProvider().getName());
    }

    private static <T, I>  T getIdentifierInstance(Payload payload, Class<T> type, Class<I> idType) {
        return ((MapHolder) MapProxy.builder(idType).withMap(payload).newInstance()).adaptTo(type);
    }

    private void cleanup(JudoRuntimeFixture runtimeFixture, final Collection<UUID> ids) {
        final EClass orderInfo = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_ORDER_INFO).orElseThrow();
        ids.forEach(id -> runtimeFixture.getDao().delete(orderInfo, id));
    }

    @SuppressWarnings("unchecked")
    @Test
    public void testSingleOrderInsertQueryDelete(JudoRuntimeFixture runtimeFixture) {
        final UUID id = init(runtimeFixture);

        final EClass _internalAP = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_INTERNAL_AP).orElseThrow();
        final Optional<EReference> _lastTwoWeekOrders = _internalAP.getEAllReferences().stream().filter(r -> "LastTwoWeekOrders".equals(r.getName())).findAny();

        final long startTs = System.currentTimeMillis();
        List<Payload> results = runtimeFixture.getDao().getAllReferencedInstancesOf(_lastTwoWeekOrders.orElseThrow(), _lastTwoWeekOrders.orElseThrow().getEReferenceType());
        final long endTs = System.currentTimeMillis();
        log.debug("Results returned in {} ms:\n{}", (endTs - startTs), results);

        assertEquals(results.size(), 1);
        Payload orderInfo = results.iterator().next();

        assertEquals(id, orderInfo.get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildShipper().getCompanyName(), orderInfo.get("shipperName"));

        LocalDateTime expectedOrderDate = buildInternationalOrder().getOrderDate();
        assertEquals(expectedOrderDate, orderInfo.get("orderDate"));
        assertEquals(buildInternationalOrder().getPriority().orElseThrow().getOrdinal(), orderInfo.get("priority"));
        assertEquals(buildShipper().getLocation(), Optional.of(orderInfo.get("shipperLocation")));

        final Collection<Map<String, Object>> categories = (Collection<Map<String, Object>>) orderInfo.get("categories");
        final Collection<Map<String, Object>> items = (Collection<Map<String, Object>>) orderInfo.get("items");
        final Collection<Map<String, Object>> discountedItemsOutOfStock = (Collection<Map<String, Object>>) orderInfo.get("discountedItemsOutOfStock");
        assertEquals(2, categories.size());
        assertEquals(4, items.size());
        assertEquals(1, discountedItemsOutOfStock.size());
        final Optional<Map<String, Object>> category1Ofcategories = categories.stream().filter(c -> Objects.equals(c.get("categoryName"), buildCategory1().getCategoryName())).findAny();
        final Optional<Map<String, Object>> category3Ofcategories = categories.stream().filter(c -> Objects.equals(c.get("categoryName"), buildCategory3().getCategoryName())).findAny();
        assertTrue(category1Ofcategories.isPresent());
        assertTrue(category3Ofcategories.isPresent());
        final Optional<Map<String, Object>> item1 = items.stream().filter(c -> Objects.equals(c.get("productName"), buildProduct1(null).getProductName())).findAny();
        final Optional<Map<String, Object>> item2 = items.stream().filter(c -> Objects.equals(c.get("productName"), buildProduct2(null).getProductName())).findAny();
        final Optional<Map<String, Object>> item3 = items.stream().filter(c -> Objects.equals(c.get("productName"), buildProduct3(null).getProductName()) && Objects.equals(c.get("quantity"), 6)).findAny();
        final Optional<Map<String, Object>> item4 = items.stream().filter(c -> Objects.equals(c.get("productName"), buildProduct3(null).getProductName()) && Objects.equals(c.get("quantity"), 2)).findAny();
        final Optional<Map<String, Object>> discountedItemOutOfStock1 = discountedItemsOutOfStock.stream().filter(c -> Objects.equals(c.get("productName"), buildProduct2(null).getProductName())).findAny();
        assertTrue(item1.isPresent());
        assertTrue(item2.isPresent());
        assertTrue(item3.isPresent());
        assertTrue(item4.isPresent());
        assertTrue(discountedItemOutOfStock1.isPresent());

        final OrderItem expectedItem1 = ((List<OrderItem>) buildInternationalOrder().getItems()).get(0);
        final OrderItem expectedItem2 = ((List<OrderItem>) buildInternationalOrder().getItems()).get(1);
        final OrderItem expectedItem3 = ((List<OrderItem>) buildInternationalOrder().getItems()).get(2);
        final OrderItem expectedItem4 = ((List<OrderItem>) buildInternationalOrder().getItems()).get(3);

        assertEquals(expectedItem1.getUnitPrice(), item1.orElseThrow().get("unitPrice"));
        assertEquals(expectedItem1.getQuantity(), item1.orElseThrow().get("quantity"));
        assertEquals(expectedItem1.getUnitPrice() * expectedItem1.getQuantity() * (1 - expectedItem1.getDiscount()), item1.orElseThrow().get("price"));
        assertEquals(expectedItem1.getDiscount(), item1.orElseThrow().get("discount"));
        assertEquals(buildProduct1(null).getProductName(), item1.orElseThrow().get("productName"));
        assertEquals(category1Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) item1.orElseThrow().get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildCategory1().getCategoryName(), ((Map<String, Object>) item1.orElseThrow().get("category")).get("categoryName"));
        assertEquals(category1Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) ((Map<String, Object>) item1.orElseThrow().get("product")).get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildProduct1(null).getProductName(), ((Map<String, Object>) item1.orElseThrow().get("product")).get("productName"));
        assertEquals(buildCategory1().getCategoryName(), ((Map<String, Object>) ((Map<String, Object>) item1.orElseThrow().get("product")).get("category")).get("categoryName"));

        assertEquals(expectedItem2.getUnitPrice(), item2.orElseThrow().get("unitPrice"));
        assertEquals(expectedItem2.getQuantity(), item2.orElseThrow().get("quantity"));
        assertEquals(expectedItem2.getUnitPrice() * expectedItem2.getQuantity() * (1 - expectedItem2.getDiscount()), item2.orElseThrow().get("price"));
        assertEquals(expectedItem2.getDiscount(), item2.orElseThrow().get("discount"));
        assertEquals(buildProduct2(null).getProductName(), item2.orElseThrow().get("productName"));
        assertEquals(category3Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) item2.orElseThrow().get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildCategory3().getCategoryName(), ((Map<String, Object>) item2.orElseThrow().get("category")).get("categoryName"));
        assertEquals(category3Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) ((Map<String, Object>) item2.orElseThrow().get("product")).get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildProduct2(null).getProductName(), ((Map<String, Object>) item2.orElseThrow().get("product")).get("productName"));
        assertEquals(buildCategory3().getCategoryName(), ((Map<String, Object>) ((Map<String, Object>) item2.orElseThrow().get("product")).get("category")).get("categoryName"));

        assertEquals(expectedItem3.getUnitPrice(), item3.orElseThrow().get("unitPrice"));
        assertEquals(expectedItem3.getQuantity(), item3.orElseThrow().get("quantity"));
        assertEquals(expectedItem3.getUnitPrice() * expectedItem3.getQuantity() * (1 - expectedItem3.getDiscount()), item3.orElseThrow().get("price"));
        assertEquals(expectedItem3.getDiscount(), item3.orElseThrow().get("discount"));
        assertEquals(buildProduct3(null).getProductName(), item3.orElseThrow().get("productName"));
        assertEquals(category1Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) item3.orElseThrow().get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildCategory1().getCategoryName(), ((Map<String, Object>) item3.orElseThrow().get("category")).get("categoryName"));
        assertEquals(category1Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) ((Map<String, Object>) item3.orElseThrow().get("product")).get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildProduct3(null).getProductName(), ((Map<String, Object>) item3.orElseThrow().get("product")).get("productName"));
        assertEquals(buildCategory1().getCategoryName(), ((Map<String, Object>) ((Map<String, Object>) item3.orElseThrow().get("product")).get("category")).get("categoryName"));

        assertEquals(expectedItem4.getUnitPrice(), item4.orElseThrow().get("unitPrice"));
        assertEquals(expectedItem4.getQuantity(), item4.orElseThrow().get("quantity"));
        assertEquals(expectedItem4.getUnitPrice() * expectedItem4.getQuantity() * (1 - expectedItem4.getDiscount()), item4.orElseThrow().get("price"));
        assertEquals(expectedItem4.getDiscount(), item4.orElseThrow().get("discount"));
        assertEquals(buildProduct3(null).getProductName(), item4.orElseThrow().get("productName"));
        assertEquals(category1Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) item4.orElseThrow().get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildCategory1().getCategoryName(), ((Map<String, Object>) item4.orElseThrow().get("category")).get("categoryName"));
        assertEquals(category1Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName()), ((Map<String, Object>) ((Map<String, Object>) item4.orElseThrow().get("product")).get("category")).get(runtimeFixture.getIdProvider().getName()));
        assertEquals(buildProduct3(null).getProductName(), ((Map<String, Object>) item4.orElseThrow().get("product")).get("productName"));
        assertEquals(buildCategory1().getCategoryName(), ((Map<String, Object>) ((Map<String, Object>) item4.orElseThrow().get("product")).get("category")).get("categoryName"));

        assertTrue((boolean) orderInfo.get("hasHeavyItem"));
        assertEquals(orderInfo.get("numberOfCategories"), categories.size());
        assertEquals(orderInfo.get("numberOfDiscountedItemsOutOfStock"), discountedItemsOutOfStock.size());
        assertEquals(orderInfo.get("numberOfItems"), items.size());
        assertFalse((boolean) orderInfo.get("shipped"));

        final double expectedTotalPrice = new BigDecimal(item1.orElseThrow().get("price").toString())
                .add(new BigDecimal(item2.orElseThrow().get("price").toString()))
                .add(new BigDecimal(item3.orElseThrow().get("price").toString()))
                .add(new BigDecimal(item4.orElseThrow().get("price").toString())).doubleValue();
        final double expectedTotalWeight = new BigDecimal(item1.orElseThrow().get("weight").toString())
                .add(new BigDecimal(item2.orElseThrow().get("weight").toString()))
                .add(new BigDecimal(item3.orElseThrow().get("weight").toString()))
                .add(new BigDecimal(item4.orElseThrow().get("weight").toString())).doubleValue();

        assertEquals(orderInfo.get("totalPrice"), expectedTotalPrice);
        assertEquals(orderInfo.get("totalWeight"), expectedTotalWeight);

        final UUID item1Id = (UUID) item1.orElseThrow().get(runtimeFixture.getIdProvider().getName());
        final EClass _orderItemQuery = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_ORDER_ITEM).orElseThrow();
        final EReference _orderItemCategory = _orderItemQuery.getEAllReferences().stream().filter(r -> "category".equals(r.getName())).findAny().orElseThrow();

        final long startTs2 = System.currentTimeMillis();
        final Collection<? extends Map<String, Object>> results2 = runtimeFixture.getDao().getNavigationResultAt(item1Id, _orderItemCategory);
        final long endTs2 = System.currentTimeMillis();
        log.debug("Results returned in {} ms:\n{}", (endTs2 - startTs2), results2);

        final UUID category1Id = (UUID) category1Ofcategories.orElseThrow().get(runtimeFixture.getIdProvider().getName());
        final EClass _categoryInfo = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_CATEGORY_INFO).orElseThrow();
        final EReference _products = _categoryInfo.getEAllReferences().stream().filter(r -> "products".equals(r.getName())).findAny().orElseThrow();

        final long startTs3 = System.currentTimeMillis();
        final Collection<? extends Map<String, Object>> results3 = runtimeFixture.getDao().getNavigationResultAt(category1Id, _products);
        final long endTs3 = System.currentTimeMillis();
        log.debug("Results returned in {} ms:\n{}", (endTs3 - startTs3), results3);

        final Optional<? extends Map<String, Object>> product3Ofcategory1 = results3.stream().filter(c -> Objects.equals(c.get("productName"), buildProduct3(null).getProductName())).findAny();

        final UUID product3Id = (UUID) product3Ofcategory1.orElseThrow().get(runtimeFixture.getIdProvider().getName());
        final EClass _productInfo = runtimeFixture.getAsmUtils().getClassByFQName(DEMO_SERVICE_PRODUCT_INFO).orElseThrow();
        final EReference _category = _productInfo.getEAllReferences().stream().filter(r -> "category".equals(r.getName())).findAny().orElseThrow();

        final long startTs4 = System.currentTimeMillis();
        final Collection<? extends Map<String, Object>> results4 = runtimeFixture.getDao().getNavigationResultAt(product3Id, _category);
        final long endTs4 = System.currentTimeMillis();
        log.debug("Results returned in {} ms:\n{}", (endTs4 - startTs4), results4);

        assertEquals(buildCategory1().getCategoryName(), results4.iterator().next().get("categoryName"));
        assertEquals(category1Id, results4.iterator().next().get(runtimeFixture.getIdProvider().getName()));

        OrderInfoDaoImpl orderInfoDao = new OrderInfoDaoImpl();
        orderInfoDao.setAsmModel(runtimeFixture.getAsmModel());
        orderInfoDao.setDao(runtimeFixture.getDao());

        List<OrderInfo> daoResult = orderInfoDao.query()
                .orderBy(OrderInfoAttribute.ORDER_DATE)
                .orderBy(OrderInfoAttribute.TOTAL_WEIGHT)
                .limit(10)
                .execute();
        assertEquals(daoResult.size(), 1);
        assertEquals(daoResult.get(0).identifier().getIdentifier(), id);

        final List<CategoryInfo> daoCategories1 = orderInfoDao.queryCategories(daoResult.get(0).identifier())
                .filterByCategoryName(matches("[Cc]ategory-[0-9]+"))
                .orderByDescending(CategoryInfoAttribute.CATEGORY_NAME)
                .limit(1)
                .execute();
        assertEquals(1, daoCategories1.size());
        assertEquals(buildCategory3().getCategoryName(), daoCategories1.get(0).getCategoryName());
        final List<CategoryInfo> daoCategories2 = orderInfoDao.queryCategories(daoResult.get(0).identifier())
                .filterBy(THIS_NAME + ".categoryName!like('Cat%')")
                .orderBy(CategoryInfoAttribute.CATEGORY_NAME)
                .maskedBy(CategoryInfoMask.categoryInfoMask()
                        .withCategoryName())
                .limit(1)
                .execute();
        assertEquals(1, daoCategories2.size());
        assertEquals(buildCategory1().getCategoryName(), daoCategories2.get(0).getCategoryName());

        cleanup(runtimeFixture, Collections.singleton(id));
    }

    private static CategoryInfo buildCategory1() {
        return CategoryInfo.builder().withCategoryName("Category-1").build();
    }

    private static CategoryInfo buildCategory2() {
        return CategoryInfo.builder().withCategoryName("Category-2").build();
    }

    private static CategoryInfo buildCategory3() {
        return CategoryInfo.builder().withCategoryName("Category-3").build();
    }

    private static ProductInfo buildProduct1(final CategoryInfo categoryInfo) {
        return ProductInfo.builder()
                .withProductName("Product-1")
                .withUnitPrice(1.11d)
                .withWeight(0.7d)
                .withUnitsInStock(10)
                .withCategory(categoryInfo)
                .build();
    }

    private static ProductInfo buildProduct2(final CategoryInfo categoryInfo) {
        return ProductInfo.builder()
                .withProductName("Product-2")
                .withUnitsInStock(0)
                .withUnitPrice(2.22d)
                .withWeight(0.1d)
                .withCategory(categoryInfo)
                .build();
    }

    private static ProductInfo buildProduct3(final CategoryInfo categoryInfo) {
        return ProductInfo.builder()
                .withProductName("Product-3")
                .withUnitPrice(3.33d)
                .withWeight(2.3d)
                .withCategory(categoryInfo)
                .build();
    }

    private static ShipperInfo buildShipper() {
        return ShipperInfo.builder()
                .withCompanyName("CompanyName")
                .withLocation(Gps.builder().latitude(47.5107529).longitude(19.0369182).build())
                .build();
    }

    private static InternationalOrderInfo buildInternationalOrder() {
        return buildInternationalOrder(null, null, null);
    }

    private static InternationalOrderInfo buildInternationalOrder(final ProductInfo product1, final ProductInfo product2, final ProductInfo product3) {
        InternationalOrderInfo internationalOrderInfo = InternationalOrderInfo.builder()
                .withCustomsDescription("customs")
                .withExciseTax(0.05)
                .withItems(ImmutableList.of(
                        OrderItem.builder()
                                .withProduct(product1)
                                .withUnitPrice(12.0)
                                .withQuantity(11)
                                .withDiscount(0.1)
                                .build(),
                        OrderItem.builder()
                                .withProduct(product2)
                                .withUnitPrice(15.0)
                                .withQuantity(21)
                                .withDiscount(0.05)
                                .build(),
                        OrderItem.builder()
                                .withProduct(product3)
                                .withUnitPrice(25.0)
                                .withQuantity(6)
                                .withDiscount(0.0)
                                .build(),
                        OrderItem.builder()
                                .withProduct(product3)
                                .withUnitPrice(25.0)
                                .withQuantity(2)
                                .withDiscount(0.0)
                                .build()
                        )
                )
                .withOrderDate(LocalDateTime.from(DateTimeFormatter.ISO_LOCAL_DATE_TIME.parse("2019-10-04T20:55:12.123")))
                .withPriority(Priority.URGENT)
                .build();

        
        return internationalOrderInfo;
    }
}
