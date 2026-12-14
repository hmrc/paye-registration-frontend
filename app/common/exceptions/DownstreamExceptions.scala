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

package common.exceptions

object DownstreamExceptions extends DownstreamExceptions

sealed trait DownstreamExceptionsType
sealed trait CurrentProfileNotFoundExceptionType extends DownstreamExceptionsType
sealed trait UnexpectedExceptionType extends DownstreamExceptionsType
sealed trait PAYEMicroserviceExceptionType extends DownstreamExceptionsType
sealed trait OfficerListNotFoundExceptionType extends DownstreamExceptionsType
sealed trait DataCacheFetchExceptionType extends DownstreamExceptionsType
sealed trait PPOBAddressNotFoundExceptionType extends DownstreamExceptionsType
sealed trait ConfirmationRefsNotFoundExceptionType extends DownstreamExceptionsType
sealed trait IncorporationInformationResponseExceptionType extends DownstreamExceptionsType
sealed trait CompanyRegistrationExceptionType extends DownstreamExceptionsType
sealed trait BusinessRegistrationExceptionType extends DownstreamExceptionsType
sealed trait AddressLookupExceptionType extends DownstreamExceptionsType

trait DownstreamExceptions {

  class CurrentProfileNotFoundException extends Exception with CurrentProfileNotFoundExceptionType

  class PAYEMicroserviceException(msg: String) extends Exception(msg) with PAYEMicroserviceExceptionType

  class OfficerListNotFoundException extends Exception with OfficerListNotFoundExceptionType

  class DataCacheFetchException(msg: String) extends Exception(msg) with DataCacheFetchExceptionType

  class PPOBAddressNotFoundException extends Exception with PPOBAddressNotFoundExceptionType

  class ConfirmationRefsNotFoundException extends Exception with ConfirmationRefsNotFoundExceptionType

  class IncorporationInformationResponseException(msg: String) extends Exception(msg) with IncorporationInformationResponseExceptionType

  class CompanyRegistrationException(msg: String) extends Exception(msg) with CompanyRegistrationExceptionType

  class BusinessRegistrationException(msg: String) extends Exception(msg) with BusinessRegistrationExceptionType

  class AddressLookupException(msg: String) extends Exception(msg) with AddressLookupExceptionType

  class UnexpectedException(msg: String) extends Exception(msg) with UnexpectedExceptionType

}
