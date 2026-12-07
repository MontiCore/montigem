package importer.importerutil;

import de.se_rwth.commons.logging.Log;
import org.eclipse.digitaltwin.aas4j.v3.model.Referable;
import org.eclipse.digitaltwin.aas4j.v3.model.Submodel;
import org.eclipse.digitaltwin.aas4j.v3.model.SubmodelElement;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementCollection;
import org.eclipse.digitaltwin.aas4j.v3.model.impl.DefaultSubmodelElementList;

import java.util.ArrayList;
import java.util.List;

public class ImporterUtils {

  public record IdentifiedAASElement(SubmodelElement sme, Referable parent, String fullId, String parentFullId) {
    @Override
    public String toString() {
      return fullId;
    }
  }

  public static List<IdentifiedAASElement> getIdentifiedAasElements(Submodel submodel) {

    List<IdentifiedAASElement> results = new ArrayList<>();
    if (submodel.getId() != null && !submodel.getId().isEmpty() ) {
      String fullIdSm = submodel.getId();

      for (SubmodelElement child : submodel.getSubmodelElements()) {
        String fullIdChild = fullIdSm + "/" + child.getIdShort();
        results.add(new IdentifiedAASElement(child, submodel, fullIdChild, fullIdSm ));
      }

      for (SubmodelElement child : submodel.getSubmodelElements()) {
        getIdentifiedAasElements(results, child, submodel, fullIdSm);
      }
    } else {
      Log.error("Submodel " + submodel.getIdShort() + " has no id or id is empty!");
    }

    return results;

  }

  private static void getIdentifiedAasElements(List<IdentifiedAASElement> results, SubmodelElement submodelElement, Referable parentElement, String fullIdParent) {
    if (submodelElement.getIdShort() == null) {
      submodelElement.setIdShort(parentElement.getIdShort() + "_Element");
    }
    switch (submodelElement.getClass().getSimpleName()) {
      case "DefaultSubmodelElementCollection" : {
        String fullIdSme = fullIdParent + "/" + submodelElement.getIdShort();

        for (SubmodelElement child : ((DefaultSubmodelElementCollection) submodelElement).getValue()) {
          String fullIdChild = fullIdSme + "/" + child.getIdShort();
          results.add(new IdentifiedAASElement(child, submodelElement, fullIdChild, fullIdSme ));
        }

        for (SubmodelElement child : ((DefaultSubmodelElementCollection) submodelElement).getValue()) {
          getIdentifiedAasElements(results, child, submodelElement, fullIdSme);
        }
        break;
      }
      case "DefaultSubmodelElementList" : {
        String fullIdSme = fullIdParent + "/" + submodelElement.getIdShort();

        for (SubmodelElement child : ((DefaultSubmodelElementList) submodelElement).getValue()) {
          if (child.getIdShort() == null) {
            child.setIdShort(submodelElement.getIdShort() + "_Element");
          }
          String fullIdChild = fullIdSme + "/" + child.getIdShort();
          results.add(new IdentifiedAASElement(child, submodelElement, fullIdChild, fullIdSme ));
        }

        for (SubmodelElement child : ((DefaultSubmodelElementList) submodelElement).getValue()) {
          getIdentifiedAasElements(results, child, submodelElement, fullIdSme);
        }
        break;
      }
      default : {break;}
    }
  }

}
