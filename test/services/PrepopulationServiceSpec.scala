/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package services

import common.exceptions.S4LFetchExceptionType
import helpers.PayeComponentSpec
import models.view.PAYEContactDetails
import models.{Address, DigitalContactDetails}
import org.mockito.ArgumentMatchers
import org.mockito.Mockito._
import play.api.libs.json.{Format, JsObject, Json}
import play.api.test.FakeRequest
import uk.gov.hmrc.http.HeaderCarrier
import uk.gov.hmrc.http.cache.client.CacheMap
import uk.gov.hmrc.mongo.cache.CacheItem

import java.time.Instant
import scala.concurrent.{ExecutionContext, Future}

class PrepopulationServiceSpec extends PayeComponentSpec {

  implicit val request: FakeRequest[_] = FakeRequest()

  class Setup {
    val service: PrepopulationService = new PrepopulationService(
      busRegConnector = mockBusinessRegistrationConnector,
      dataCacheService = mockDataCacheService
    ) {
      override implicit val ec: ExecutionContext = scala.concurrent.ExecutionContext.Implicits.global
    }
  }

  val addr1: Address = Address(
    line1 = "line 1",
    line2 = "line 2",
    line3 = Some("line 3"),
    line4 = Some("line 4"),
    postCode = Some("TE1 1ST"),
    country = None,
    auditRef = Some("tstAuditRef")
  )

  val addr2: Address = Address(
    line1 = "line one",
    line2 = "line two",
    line3 = None,
    line4 = None,
    postCode = Some("TE1 2ST"),
    country = None
  )

  val addr3: Address = Address(
    line1 = "line",
    line2 = "other line",
    line3 = Some("line 3"),
    line4 = Some("line 4"),
    postCode = None,
    country = Some("UK"),
    auditRef = Some("tstAuditRef2")
  )

  val regId = "55555"

  val validDigitalContact: DigitalContactDetails = DigitalContactDetails(Some("a@b.c"), Some("123"), Some("321"))
  val validContactDetails: PAYEContactDetails = PAYEContactDetails("testName", validDigitalContact)

  "getBusinessContactDetails" should {
    "return optional digital contact details" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveContactDetails(ArgumentMatchers.eq(regId))(ArgumentMatchers.eq(hc), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(validContactDetails)))

      await(service.getBusinessContactDetails(regId)) mustBe Some(validDigitalContact)
    }
    "return no digital contact details" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveContactDetails(ArgumentMatchers.eq(regId))(ArgumentMatchers.eq(hc), ArgumentMatchers.any()))
        .thenReturn(Future.successful(None))

      await(service.getBusinessContactDetails(regId)) mustBe None
    }
  }

  "getPAYEContactDetails" should {
    "return optional contact details" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveContactDetails(ArgumentMatchers.eq(regId))(ArgumentMatchers.eq(hc), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some(validContactDetails)))

      await(service.getPAYEContactDetails(regId)) mustBe Some(validContactDetails)
    }
    "return no contact details" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveContactDetails(ArgumentMatchers.eq(regId))(ArgumentMatchers.eq(hc), ArgumentMatchers.any()))
        .thenReturn(Future.successful(None))

      await(service.getPAYEContactDetails(regId)) mustBe None
    }
  }

  "saveContactDetails" should {
    "save contact details" in new Setup {
      when(mockBusinessRegistrationConnector.upsertContactDetails(ArgumentMatchers.eq(regId), ArgumentMatchers.any[PAYEContactDetails])(ArgumentMatchers.eq(hc), ArgumentMatchers.any()))
        .thenReturn(Future.successful(validContactDetails))

      await(service.saveContactDetails(regId, validContactDetails)) mustBe validContactDetails
    }
  }

  "FilterAddresses" should {
    "return an address map when no duplicates and no address is different" in new Setup {
      val addresses: Seq[Address] = Seq(addr1, addr2)
      val resMap: Map[Int, Address] = Map(0 -> addr1, 1 -> addr2)
      service.filterAddresses(addresses, Seq(addr3)) mustBe resMap
    }

    "filter out duplicates" in new Setup {
      val addresses: Seq[Address] = Seq(addr1, addr2, addr1)
      val resMap: Map[Int, Address] = Map(0 -> addr1, 1 -> addr2)
      service.filterAddresses(addresses, Seq(addr3)) mustBe resMap
    }

    "filter out address when it is the same as one of the passed addresses" in new Setup {
      val addresses: Seq[Address] = Seq(addr1, addr2, addr3)
      val resMap: Map[Int, Address] = Map(0 -> addr2, 1 -> addr3)
      service.filterAddresses(addresses, Seq(addr1)) mustBe resMap
    }

    "filter out multiple addresses when it is the same as one of the passed addresses" in new Setup {
      val addresses: Seq[Address] = Seq(addr1, addr2, addr3)
      val resMap: Map[Int, Address] = Map(0 -> addr2)
      service.filterAddresses(addresses, Seq(addr1, addr3)) mustBe resMap
    }

    "handle an empty list" in new Setup {
      val addresses: Seq[Nothing] = Seq.empty
      val resMap: Map[Nothing, Nothing] = Map.empty
      service.filterAddresses(addresses, Seq(addr3, addr2)) mustBe resMap
    }
  }

  "GetAddresses" should {
    "return a list of addresses" in new Setup {
      val regId = "regID"
      val cacheItem: CacheItem = CacheItem("PrePopAddresses",JsObject.empty,Instant.now,Instant.now)
      when(mockBusinessRegistrationConnector.retrieveAddresses(ArgumentMatchers.contains(regId))(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Seq(addr1, addr2)))
      when(mockDataCacheService.saveForm[Map[Int,Address]](ArgumentMatchers.contains(regId), ArgumentMatchers.contains("PrePopAddresses"), ArgumentMatchers.any())
      (ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[Map[Int,Address]]]()))
        .thenReturn(Future.successful(cacheItem))

      await(service.getPrePopAddresses(regId, addr3, None, None)) mustBe Map(0 -> addr1, 1 -> addr2)
    }
  }

  "SaveAddress" should {
    "save an address" in new Setup {
      val regId = "12345"
      when(mockBusinessRegistrationConnector.upsertAddress(ArgumentMatchers.contains(regId), ArgumentMatchers.any[Address]())(ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any()))
        .thenReturn(Future.successful(addr1))

      await(service.saveAddress(regId, addr1)) mustBe addr1
    }
  }

  "GetAddress" should {
    "fetch an address by ID" in new Setup {
      val regId = "9999"
      val jsAddr1: JsObject = Json.toJson(addr1).as[JsObject]
      val jsAddr2: JsObject = Json.toJson(addr2).as[JsObject]
      val jsAddr3: JsObject = Json.toJson(addr3).as[JsObject]
      val jsObject: JsObject = Json.obj(
        "0" -> jsAddr1,
        "1" -> jsAddr2,
        "2" -> jsAddr3
      )
      val cacheItem: CacheItem = CacheItem("PrePopAddresses",jsObject,Instant.now,Instant.now)
      when(mockDataCacheService.saveForm[Map[Int,Address]](ArgumentMatchers.contains(regId), ArgumentMatchers.contains("PrePopAddresses"), ArgumentMatchers.any())
        (ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[Map[Int,Address]]]()))
        .thenReturn(Future.successful(cacheItem))

      await(service.getAddress(regId, 1)) mustBe addr2
    }

    "throw an exception when no addresses are returned from S4L" in new Setup {
      val regId = "9999"
      val cacheItem: CacheItem = CacheItem("PrePopAddresses",JsObject.empty,Instant.now,Instant.now)

      when(mockDataCacheService.saveForm[Map[Int,Address]](ArgumentMatchers.contains(regId), ArgumentMatchers.contains("PrePopAddresses"), ArgumentMatchers.any())
        (ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[Map[Int,Address]]]()))
        .thenReturn(Future.successful(cacheItem))

      intercept[S4LFetchExceptionType](await(service.getAddress(regId, 1)))
    }
    "throw an exception when there is no address corresponding to the passed key returned from S4L" in new Setup {
      val regId = "9999"
      val jsAddr1: JsObject = Json.toJson(addr1).as[JsObject]
      val jsAddr2: JsObject = Json.toJson(addr2).as[JsObject]
      val jsObject: JsObject = Json.obj(
        "0" -> jsAddr1,
        "1" -> jsAddr2
      )
      val cacheItem: CacheItem = CacheItem("PrePopAddresses",jsObject,Instant.now,Instant.now)
      when(mockDataCacheService.saveForm[Map[Int,Address]](ArgumentMatchers.contains(regId), ArgumentMatchers.contains("PrePopAddresses"), ArgumentMatchers.any())
        (ArgumentMatchers.any[HeaderCarrier](), ArgumentMatchers.any[Format[Map[Int,Address]]]()))
        .thenReturn(Future.successful(cacheItem))

      intercept[S4LFetchExceptionType](await(service.getAddress(regId, 2)))
    }
  }

  "getTradingName" should {
    "return Some of trading name from Business Reg Connector" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveTradingName(ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(Some("foo")))

      await(service.getTradingName("1")) mustBe Some("foo")
    }
    "return None of trading name from Business Reg Connector" in new Setup {
      when(mockBusinessRegistrationConnector.retrieveTradingName(ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful(None))

      await(service.getTradingName("1")) mustBe None
    }
  }

  "saveTradingName" should {
    "return String from Business Reg Connector" in new Setup {
      when(mockBusinessRegistrationConnector.upsertTradingName(ArgumentMatchers.any(), ArgumentMatchers.any())(ArgumentMatchers.any(), ArgumentMatchers.any()))
        .thenReturn(Future.successful("foo"))

      await(service.saveTradingName("1", "foo")) mustBe "foo"
    }
  }
}