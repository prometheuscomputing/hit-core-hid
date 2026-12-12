package gov.nist.hit.core.domain;

import java.util.Date;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.Index;
import javax.persistence.Table;
import javax.validation.constraints.NotNull;


@Entity
// The tool scope delete removes these rows by domain. Without the index that reads and locks the whole table.
@Table(indexes = {@Index(name = "idx_transportforms_domain", columnList = "domain")})
public class TransportForms extends TestResource {

  private static final long serialVersionUID = 8805967508478985159L;

  @Id
  @GeneratedValue(strategy = GenerationType.AUTO)
  private Long id;

  @NotNull
  private String protocol;

  private String description;


  @NotNull
  @Column(columnDefinition = "LONGTEXT")
  private String taInitiatorForm;

  @NotNull
  @Column(columnDefinition = "LONGTEXT")
  private String sutInitiatorForm;


  
  
  public TransportForms() {
	super();
	this.updateDate = new Date();
  }

  public String getProtocol() {
	  return protocol;
  }

  public void setProtocol(String protocol) {
    this.protocol = protocol;
  }

  public String getTaInitiatorForm() {
    return taInitiatorForm;
  }

  public void setTaInitiatorForm(String taInitiatorForm) {
    this.taInitiatorForm = taInitiatorForm;
  }

  public String getSutInitiatorForm() {
    return sutInitiatorForm;
  }

  public void setSutInitiatorForm(String sutInitiatorForm) {
    this.sutInitiatorForm = sutInitiatorForm;
  }

  public Long getId() {
    return id;
  }

  public void setId(Long id) {
    this.id = id;
  }


  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }



}
