package com.delibera.notification.web;

import com.delibera.notification.service.ClocheService;
import com.delibera.notification.service.NotificationVue;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.Map;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cloche : notifications de l'utilisateur connecté (décision 0039). */
@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "M10 – Notifications", description = "Notifications de la cloche de l'utilisateur "
    + "connecté : jury, réclamations, résultats publiés. Conservées 15 jours.")
class NotificationController {

  private static final String PROBLEME = "application/problem+json";

  private final ClocheService service;

  NotificationController(ClocheService service) {
    this.service = service;
  }

  @Operation(summary = "Lister mes notifications",
      description = "Notifications de l'utilisateur connecté, les plus récentes d'abord "
          + "(50 par page au plus). Aucune permission : chacun ne voit que les siennes.")
  @ApiResponse(responseCode = "200", description = "Page de notifications")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : compte de la plateforme, "
          + "sans école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping
  Page<NotificationVue> lister(@ParameterObject @PageableDefault(size = 20) Pageable page) {
    return service.lister(page);
  }

  @Operation(summary = "Compter mes notifications non lues",
      description = "Nombre affiché sur la pastille de la cloche.")
  @ApiResponse(responseCode = "200", description = "{\"nombre\": 3}")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : compte de la plateforme, "
          + "sans école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @GetMapping("/non-lues")
  Map<String, Long> nombreNonLues() {
    return Map.of("nombre", service.nombreNonLues());
  }

  @Operation(summary = "Marquer une notification comme lue")
  @ApiResponse(responseCode = "200", description = "Notification lue",
      content = @Content(schema = @Schema(implementation = NotificationVue.class)))
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : compte de la plateforme, "
          + "sans école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "404", description = "RESSOURCE_INTROUVABLE : notification "
          + "absente ou adressée à un autre compte",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/{id}/lue")
  NotificationVue marquerLue(
      @Parameter(description = "Identifiant de la notification", example = "42")
          @PathVariable Long id) {
    return service.marquerLue(id);
  }

  @Operation(summary = "Marquer toutes mes notifications comme lues")
  @ApiResponse(responseCode = "200", description = "{\"nombre\": 3} : notifications marquées")
  @ApiResponse(responseCode = "401", description = "Jeton absent, invalide ou expiré",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @ApiResponse(responseCode = "403", description = "ACCES_REFUSE : compte de la plateforme, "
          + "sans école",
      content = @Content(mediaType = PROBLEME,
          schema = @Schema(implementation = ProblemDetail.class)))
  @PostMapping("/lues")
  Map<String, Integer> marquerToutesLues() {
    return Map.of("nombre", service.marquerToutesLues());
  }
}
