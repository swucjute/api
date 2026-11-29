package com.swucjute.api.domain.member.repository;

import com.swucjute.api.domain.member.entity.ChurchMember;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChurchMemberRepository extends JpaRepository<ChurchMember, Long> {

  /**
   * 본인 확인용 완전 일치: 이름 포함(홍길동A 등 대응) + 생년월일 + 전화번호가 모두 일치하는 교적. 청년부 등록 조회와 프로필 등록의 자동 연결(=자동 승인)에
   * 사용한다. 하나라도 다르면 자동 승인하지 않고 교적 등록 요청으로 보낸다.
   */
  @Query(
      "SELECT cm FROM ChurchMember cm "
          + "WHERE cm.name LIKE CONCAT('%', :name, '%') "
          + "AND cm.birthDate = :birthDate AND cm.phoneNumber = :phoneNumber")
  List<ChurchMember> findExactMatches(
      @Param("name") String name,
      @Param("birthDate") LocalDate birthDate,
      @Param("phoneNumber") String phoneNumber);

  /**
   * 유사 후보: 이름 포함 + (생년월일 또는 전화번호 일치). 번호 변경 등으로 완전 일치하지 않는 사람을 교적 담당자가 판단할 수 있도록 교적 등록 요청 화면에서만
   * 보여준다. 본인 확인(자동 연결)에는 쓰지 않는다.
   */
  @Query(
      "SELECT cm FROM ChurchMember cm "
          + "WHERE cm.name LIKE CONCAT('%', :name, '%') "
          + "AND (cm.birthDate = :birthDate OR cm.phoneNumber = :phoneNumber)")
  List<ChurchMember> findCandidates(
      @Param("name") String name,
      @Param("birthDate") LocalDate birthDate,
      @Param("phoneNumber") String phoneNumber);
}
