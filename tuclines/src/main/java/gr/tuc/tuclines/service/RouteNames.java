package gr.tuc.tuclines.service;

import gr.tuc.tuclines.dao.PortDao;
import gr.tuc.tuclines.model.Port;
import gr.tuc.tuclines.model.Sailing;

/** «Χανιά (Σούδα) → Πειραιάς» από τους κωδικούς λιμανιών, για μηνύματα και οθόνες. */
public class RouteNames {
    private final PortDao ports;
    public RouteNames(PortDao ports) { this.ports = ports; }

    public String port(String id) { return ports.findById(id).map(Port::getName).orElse(id); }
    public String of(Sailing s) { return port(s.getOriginPortId()) + " → " + port(s.getDestinationPortId()); }
}
