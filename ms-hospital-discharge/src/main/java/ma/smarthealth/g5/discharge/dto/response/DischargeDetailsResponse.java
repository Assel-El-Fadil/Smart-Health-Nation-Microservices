package ma.smarthealth.g5.discharge.dto.response;
import java.util.List;
public record DischargeDetailsResponse(DischargeResponse workflow, List<DischargeStepResponse> steps) {}

