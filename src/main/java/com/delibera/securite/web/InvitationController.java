package com.delibera.securite.web;

import com.delibera.securite.service.InvitationService;
import com.delibera.securite.service.InvitationService.ContexteInvitation;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Réponse à l'invitation d'une école (décision 0044). Routes publiques : le jeton du lien reçu
 * par e-mail désigne le compte et l'école ; un lien invalide répond INVITATION_INVALIDE (422).
 */
@RestController
@RequestMapping("/api/v1/auth/invitation")
@Tag(name = DocumentationSecurite.TAG, description = DocumentationSecurite.TAG_DESCRIPTION)
class InvitationController {

  private final InvitationService invitations;

  InvitationController(InvitationService invitations) {
    this.invitations = invitations;
  }

  /** Jeton du lien d'invitation ; jamais écrit dans les journaux. */
  record InvitationRequete(String jeton) {

    @Override
    public String toString() {
      return "InvitationRequete[…]";
    }
  }

  @Schema(description = "Invitation d'une école (décision 0044)")
  record InvitationReponse(
      @Schema(description = "Prénom du compte invité", example = "Paule") String prenom,
      @Schema(description = "Nom du compte invité", example = "Exemple") String nom,
      @Schema(description = "E-mail du compte", example = "p.exemple@ecole.test") String email,
      @Schema(description = "École qui invite", example = "Institut d'exemple") String nomEcole,
      @Schema(description = "Sigle de l'école", example = "IDE") String sigleEcole,
      @Schema(description = "Fin de validité du lien (UTC)", example = "2027-01-04T09:00:00Z")
          Instant expireLe) {

    static InvitationReponse de(ContexteInvitation c) {
      return new InvitationReponse(c.prenom(), c.nom(), c.email(), c.nomEcole(), c.sigleEcole(),
          c.expireLe());
    }
  }

  @PostMapping("/contexte")
  @Operation(summary = "Lire une invitation encore valable",
      description = "Décision 0044. Page « Invitation » : compte et école qui invite. Lecture "
          + "seule. INVITATION_INVALIDE (422) si le lien a expiré, a servi ou a été remplacé.")
  InvitationReponse contexte(@RequestBody InvitationRequete requete) {
    return InvitationReponse.de(invitations.contexte(requete.jeton()));
  }

  @PostMapping("/acceptation")
  @Operation(summary = "Accepter une invitation",
      description = "Décision 0044. L'école devient accessible au compte et apparaît dans son "
          + "sélecteur d'école. INVITATION_INVALIDE (422).")
  InvitationReponse accepter(@RequestBody InvitationRequete requete) {
    return InvitationReponse.de(invitations.accepter(requete.jeton()));
  }

  @PostMapping("/refus")
  @Operation(summary = "Refuser une invitation",
      description = "Décision 0044. Le rattachement et les rôles préparés par l'école sont "
          + "retirés ; le compte ne change pas. INVITATION_INVALIDE (422).")
  InvitationReponse refuser(@RequestBody InvitationRequete requete) {
    return InvitationReponse.de(invitations.refuser(requete.jeton()));
  }
}
